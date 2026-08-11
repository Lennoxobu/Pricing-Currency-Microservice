package dev.golibe_fx.pricing_currency_microservice.domain.aggregate;

import dev.golibe_fx.pricing_currency_microservice.domain.event.*;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;


/**
 * Comprehensive test suite for PricingPolicy aggregate root.
 *
 * Tests the PricingPolicy aggregate following DDD principles with focus on
 * business logic, domain events, aggregate boundaries, and invariant enforcement.
 * Coupon lifecycle (activate/deactivate) is tested in CouponsTest — the aggregate
 * holds only a CouponId reference to respect aggregate boundaries.
 *
 * @see PricingPolicy
 * @see VotePrice
 * @see CouponId
 */
@DisplayName("PricingPolicy Aggregate Root Tests")
@ExtendWith(MockitoExtension.class)
public class PricingPolicyTest {

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.NGN, DomainCurrency.USD));

    private PricingPolicyId policyId;
    private EditionId editionId;
    private EventId eventId;
    private VotePrice votePrice;
    private Money validMoney;
    private CouponId validCouponId;

    @BeforeEach
    void setUp() {
        policyId = new PricingPolicyId(UUID.randomUUID());
        editionId = new EditionId(UUID.randomUUID());
        eventId = new EventId(UUID.randomUUID());
        validMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);
        votePrice = VotePrice.create(validMoney, 5, 1);
        validCouponId = new CouponId(UUID.randomUUID());
    }

    @Test
    @DisplayName("Should create new PricingPolicy using factory method")
    void shouldCreateNewPricingPolicyUsingFactoryMethod() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        assertThat(policy.getId()).isEqualTo(policyId);
        assertThat(policy.getEditionId()).isEqualTo(editionId);
        assertThat(policy.getEventId()).isEqualTo(eventId);
        assertThat(policy.getPrice()).isEqualTo(votePrice);
        assertThat(policy.getAppliedCoupon()).isEmpty();
        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
        assertThat(policy.getCreatedAt()).isNotNull();
        assertThat(policy.getUpdatedAt()).isNotNull();
        assertThat(policy.getCreatedAt()).isEqualTo(policy.getUpdatedAt());
    }

    @Test
    @DisplayName("Should record PriceRuleCreatedEvent when creating new policy")
    void shouldRecordPriceRuleCreatedEventWhenCreatingNewPolicy() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        List<DomainEvent> events = policy.pullUncommittedEvents();

        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PriceRuleCreatedEvent.class);

        PriceRuleCreatedEvent event = (PriceRuleCreatedEvent) events.get(0);
        assertThat(event.getPricingPolicyId()).isEqualTo(policyId);
        assertThat(event.getEditionId()).isEqualTo(editionId);
        assertThat(event.getEventId()).isEqualTo(eventId);
    }

    @Test
    @DisplayName("Should rehydrate PricingPolicy from repository data")
    void shouldRehydratePricingPolicyFromRepositoryData() {
        Instant createdAt = Instant.now().minusSeconds(3600);
        Instant updatedAt = Instant.now();
        Optional<CouponId> appliedCoupon = Optional.of(validCouponId);
        PricingPolicy.Status status = PricingPolicy.Status.ACTIVE;

        PricingPolicy policy = PricingPolicy.rehydrate(
                policyId, editionId, eventId, votePrice, appliedCoupon, status, createdAt, updatedAt
        );

        assertThat(policy.getId()).isEqualTo(policyId);
        assertThat(policy.getEditionId()).isEqualTo(editionId);
        assertThat(policy.getEventId()).isEqualTo(eventId);
        assertThat(policy.getPrice()).isEqualTo(votePrice);
        assertThat(policy.getAppliedCoupon()).isEqualTo(appliedCoupon);
        assertThat(policy.getStatus()).isEqualTo(status);
        assertThat(policy.getCreatedAt()).isEqualTo(createdAt);
        assertThat(policy.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(policy.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should update vote price amount and record events")
    void shouldUpdateVotePriceAmountAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        Money newAmount = Money.of(DomainCurrency.GBP, 1500L, currencyAllowedSpec);
        VotePrice originalPrice = policy.getPrice();

        policy.updateVotePriceAmount(newAmount);

        assertThat(policy.getPrice().getPrice()).isEqualTo(newAmount);
        assertThat(policy.getPrice().getMinQty()).isEqualTo(originalPrice.getMinQty());
        assertThat(policy.getPrice().getStepQty()).isEqualTo(originalPrice.getStepQty());
        assertThat(policy.getPrice().getCap()).isEqualTo(originalPrice.getCap());

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOf(VotePriceUpdatedEvent.class);
        assertThat(events.get(1)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should not update vote price amount if same value")
    void shouldNotUpdateVotePriceAmountIfSameValue() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        Money sameAmount = policy.getPrice().getPrice();
        Instant originalUpdatedAt = policy.getUpdatedAt();

        policy.updateVotePriceAmount(sameAmount);

        assertThat(policy.getUpdatedAt()).isEqualTo(originalUpdatedAt);
        assertThat(policy.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should update minimum quantity and record events")
    void shouldUpdateMinimumQuantityAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.updateVotePriceMinimumQuantity(10);

        assertThat(policy.getPrice().getMinQty()).isEqualTo(10);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOf(VotePriceUpdatedEvent.class);
        assertThat(events.get(1)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should update step quantity and record events")
    void shouldUpdateStepQuantityAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.updateVotePriceStepQuantity(5);

        assertThat(policy.getPrice().getStepQty()).isEqualTo(5);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOf(VotePriceUpdatedEvent.class);
        assertThat(events.get(1)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should set vote price cap and record events")
    void shouldSetVotePriceCapAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.setVotePriceCap(100);

        assertThat(policy.getPrice().getCap()).isPresent().contains(100);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOf(VotePriceUpdatedEvent.class);
        assertThat(events.get(1)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should remove vote price cap and record events")
    void shouldRemoveVotePriceCapAndRecordEvents() {
        VotePrice priceWithCap = VotePrice.createWithCap(validMoney, 5, 1, 50);
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, priceWithCap);
        policy.pullUncommittedEvents();

        policy.removeVotePriceCap();

        assertThat(policy.getPrice().getCap()).isEmpty();

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(3);
        assertThat(events.get(0)).isInstanceOf(VotePriceCapRemovedEvent.class);
        assertThat(events.get(1)).isInstanceOf(VotePriceUpdatedEvent.class);
        assertThat(events.get(2)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should not remove cap if none exists")
    void shouldNotRemoveCapIfNoneExists() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.removeVotePriceCap();

        assertThat(policy.getPrice().getCap()).isEmpty();
        assertThat(policy.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should apply coupon by ID and record event")
    void shouldApplyCouponAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.applyCoupon(validCouponId);

        assertThat(policy.getAppliedCoupon()).isPresent().contains(validCouponId);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PromoAppliedToPriceEvent.class);
    }

    @Test
    @DisplayName("Should remove coupon and record event")
    void shouldRemoveCouponAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.applyCoupon(validCouponId);
        policy.pullUncommittedEvents();

        policy.removeCoupon();

        assertThat(policy.getAppliedCoupon()).isEmpty();

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PriceRuleUpdatedEvent.class);
    }

    @Test
    @DisplayName("Should deactivate policy and record event")
    void shouldDeactivatePolicyAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.deactivate();

        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DEACTIVATED);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PriceRuleDeactivatedEvent.class);
    }

    @Test
    @DisplayName("Should reactivate policy and record event")
    void shouldReactivatePolicyAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.deactivate();
        policy.pullUncommittedEvents();

        policy.reactivate();

        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PriceRuleActivatedEvent.class);
    }

    @Test
    @DisplayName("Should soft delete policy and record event")
    void shouldSoftDeletePolicyAndRecordEvents() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents();

        policy.softDelete();

        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DELETED);

        List<DomainEvent> events = policy.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PriceRuleDeletedEvent.class);
    }

    @Test
    @DisplayName("Should not change status if already in target state")
    void shouldNotChangeStatusIfAlreadyInTargetState() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.deactivate();
        policy.pullUncommittedEvents();

        policy.deactivate();

        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DEACTIVATED);
        assertThat(policy.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should maintain aggregate consistency during multiple operations")
    void shouldMaintainAggregateConsistencyDuringUpdates() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        Instant originalCreatedAt = policy.getCreatedAt();

        policy.applyCoupon(validCouponId);
        Money newAmount = Money.of(DomainCurrency.GBP, 2000L, currencyAllowedSpec);
        policy.updateVotePriceAmount(newAmount);

        assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
        assertThat(policy.getAppliedCoupon()).isPresent().contains(validCouponId);
        assertThat(policy.getPrice().getPrice()).isEqualTo(newAmount);
        assertThat(policy.getCreatedAt()).isEqualTo(originalCreatedAt);
        assertThat(policy.getUpdatedAt()).isAfter(originalCreatedAt);
    }

    @Test
    @DisplayName("Should clear uncommitted events after pulling")
    void shouldClearUncommittedEventsAfterPulling() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        List<DomainEvent> events1 = policy.pullUncommittedEvents();
        List<DomainEvent> events2 = policy.pullUncommittedEvents();

        assertThat(events1).hasSize(1);
        assertThat(events2).isEmpty();
    }

    // ========== Effective price (derived read state) ==========

    @Test
    @DisplayName("Should fall back to the base price when no effective price is attached")
    void shouldFallBackToBasePriceWhenNoEffectivePriceIsAttached() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        assertThat(policy.getEffectivePrice().getValue()).isEqualByComparingTo(validMoney.getValue());
        assertThat(policy.getEffectivePrice().getCurrency()).isEqualTo(DomainCurrency.GBP);
    }

    @Test
    @DisplayName("Should return the attached effective price without altering the base price")
    void shouldReturnAttachedEffectivePriceWithoutAlteringBasePrice() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        Money discountedPrice = Money.of(DomainCurrency.GBP, 750L, currencyAllowedSpec);

        policy.attachEffectivePrice(discountedPrice);

        assertThat(policy.getEffectivePrice().getValue()).isEqualByComparingTo(BigDecimal.valueOf(750L));
        // The stored base price must be untouched, otherwise a later save would
        // persist the discount and the next read would discount it again
        assertThat(policy.getPrice().getPrice().getValue()).isEqualByComparingTo(BigDecimal.valueOf(1000L));
    }

    @Test
    @DisplayName("Should record no domain event when attaching an effective price")
    void shouldRecordNoDomainEventWhenAttachingEffectivePrice() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);
        policy.pullUncommittedEvents(); // drain the creation event

        policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, 750L, currencyAllowedSpec));

        // Applying a coupon does not change the price rule, so a price-change event
        // here would be a false signal to downstream consumers
        assertThat(policy.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should start without an effective price when rehydrated from the repository")
    void shouldStartWithoutEffectivePriceWhenRehydrated() {
        PricingPolicy policy = PricingPolicy.rehydrate(
                policyId, editionId, eventId, votePrice,
                Optional.of(validCouponId), PricingPolicy.Status.ACTIVE,
                Instant.now().minusSeconds(3600), Instant.now()
        );

        assertThat(policy.getEffectivePrice().getValue()).isEqualByComparingTo(validMoney.getValue());
    }

    @Test
    @DisplayName("Should reject a null effective price")
    void shouldRejectNullEffectivePrice() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        assertThatThrownBy(() -> policy.attachEffectivePrice(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should keep the base price stable across repeated attachments")
    void shouldKeepBasePriceStableAcrossRepeatedAttachments() {
        PricingPolicy policy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, 750L, currencyAllowedSpec));
        policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, 600L, currencyAllowedSpec));

        // Each attachment replaces the last and is derived from the same base,
        // so repeated reads cannot compound the discount
        assertThat(policy.getEffectivePrice().getValue()).isEqualByComparingTo(BigDecimal.valueOf(600L));
        assertThat(policy.getPrice().getPrice().getValue()).isEqualByComparingTo(BigDecimal.valueOf(1000L));
    }
}
