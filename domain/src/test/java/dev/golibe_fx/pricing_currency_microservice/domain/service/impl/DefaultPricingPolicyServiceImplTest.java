package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.event.*;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PricingPolicyException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.VotePriceCapException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests.CouponPolicyOperationResult;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CouponValidSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.VotePriceSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Comprehensive test suite for DefaultPricingPolicyServiceImpl.
 *
 * Real domain objects are used for all specs, VOs, and aggregates.
 * Only infrastructure service ports (CurrencyConversionService,
 * PromotionApplicationService) are mocked — per CLAUDE.md.
 *
 * @see DefaultPricingPolicyServiceImpl
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DefaultPricingPolicyServiceImpl Tests")
public class DefaultPricingPolicyServiceImplTest {

    // Real domain specifications — never mocked per CLAUDE.md
    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));
    private final CouponValidSpecification couponValidSpec = new CouponValidSpecification();
    private final VotePriceSpecification votePriceSpec = new VotePriceSpecification();

    // Wider spec used only to construct Money in currencies the service rejects (e.g. CAD test setup)
    private final CurrencyAllowedSpecification widerSpec =
            new CurrencyAllowedSpecification(
                    List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN, DomainCurrency.CAD));

    // Mocked infrastructure service ports
    @Mock private CurrencyConversionService currencyConversionService;
    @Mock private PromotionApplicationService promotionApplicationService;

    private DefaultPricingPolicyServiceImpl service;
    private EditionId editionId;
    private EventId eventId;
    private Money validGbpMoney;
    private VotePrice validVotePrice;

    @BeforeEach
    void setUp() {
        service = new DefaultPricingPolicyServiceImpl(
                couponValidSpec, votePriceSpec, currencyAllowedSpec,
                currencyConversionService, promotionApplicationService
        );
        editionId = new EditionId(UUID.randomUUID());
        eventId = new EventId(UUID.randomUUID());
        validGbpMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);
        validVotePrice = VotePrice.create(validGbpMoney, 5, 1);
    }

    /**
     * Creates a valid ACTIVE policy and drains its PriceRuleCreatedEvent so
     * subsequent event assertions only see events from the operation under test.
     */
    private PricingPolicy freshPolicy() {
        PricingPolicy policy = service.createPricingPolicy(editionId, eventId, validVotePrice);
        policy.pullUncommittedEvents();
        return policy;
    }

    // ========== Constructor ==========

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should construct service with all valid parameters")
        void shouldConstructServiceWithAllValidParameters() {
            assertThatCode(() -> new DefaultPricingPolicyServiceImpl(
                    couponValidSpec, votePriceSpec, currencyAllowedSpec,
                    currencyConversionService, promotionApplicationService
            )).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should throw NullPointerException when couponValidSpec is null")
        void shouldThrowNPEWhenCouponValidSpecIsNull() {
            assertThatThrownBy(() -> new DefaultPricingPolicyServiceImpl(
                    null, votePriceSpec, currencyAllowedSpec,
                    currencyConversionService, promotionApplicationService
            )).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when votePriceSpec is null")
        void shouldThrowNPEWhenVotePriceSpecIsNull() {
            assertThatThrownBy(() -> new DefaultPricingPolicyServiceImpl(
                    couponValidSpec, null, currencyAllowedSpec,
                    currencyConversionService, promotionApplicationService
            )).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when currencyAllowedSpec is null")
        void shouldThrowNPEWhenCurrencyAllowedSpecIsNull() {
            assertThatThrownBy(() -> new DefaultPricingPolicyServiceImpl(
                    couponValidSpec, votePriceSpec, null,
                    currencyConversionService, promotionApplicationService
            )).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when currencyConversionService is null")
        void shouldThrowNPEWhenCurrencyConversionServiceIsNull() {
            assertThatThrownBy(() -> new DefaultPricingPolicyServiceImpl(
                    couponValidSpec, votePriceSpec, currencyAllowedSpec,
                    null, promotionApplicationService
            )).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when promotionApplicationService is null")
        void shouldThrowNPEWhenPromotionApplicationServiceIsNull() {
            assertThatThrownBy(() -> new DefaultPricingPolicyServiceImpl(
                    couponValidSpec, votePriceSpec, currencyAllowedSpec,
                    currencyConversionService, null
            )).isInstanceOf(NullPointerException.class);
        }
    }

    // ========== createPricingPolicy ==========

    @Nested
    @DisplayName("createPricingPolicy Tests")
    class CreatePricingPolicyTests {

        @Test
        @DisplayName("Should create ACTIVE policy with correct fields for GBP input without conversion")
        void shouldCreateActivePolicyWithCorrectFieldsForGbpInputWithoutConversion() {
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, validVotePrice);

            assertThat(policy.getEditionId()).isEqualTo(editionId);
            assertThat(policy.getEventId()).isEqualTo(eventId);
            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
            assertThat(policy.getPrice().getPrice().getCurrency()).isEqualTo(DomainCurrency.GBP);
            verifyNoInteractions(currencyConversionService);
        }

        @Test
        @DisplayName("Should record exactly one PriceRuleCreatedEvent on policy creation")
        void shouldRecordExactlyOnePriceRuleCreatedEventOnPolicyCreation() {
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, validVotePrice);

            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(PriceRuleCreatedEvent.class);
        }

        @Test
        @DisplayName("Should store USD price as-is without conversion when USD is an allowed currency")
        void shouldStoreUsdPriceAsIsWithoutConversionWhenUsdIsAllowed() {
            Money usdMoney = Money.of(DomainCurrency.USD, 1300L, currencyAllowedSpec);
            VotePrice usdVotePrice = VotePrice.create(usdMoney, 5, 1);

            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, usdVotePrice);

            verifyNoInteractions(currencyConversionService);
            assertThat(policy.getPrice().getPrice().getCurrency()).isEqualTo(DomainCurrency.USD);
            assertThat(policy.getPrice().getPrice().getValue()).isEqualTo(usdMoney.getValue());
        }

        @Test
        @DisplayName("Should preserve cap when creating policy with non-GBP VotePrice")
        void shouldPreserveCapWhenCreatingPolicyWithNonGbpVotePrice() {
            Money usdMoney = Money.of(DomainCurrency.USD, 1300L, currencyAllowedSpec);
            VotePrice usdVotePriceWithCap = VotePrice.createWithCap(usdMoney, 5, 1, 100);

            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, usdVotePriceWithCap);

            verifyNoInteractions(currencyConversionService);
            assertThat(policy.getPrice().getCap()).isPresent().contains(100);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when VotePrice currency is not supported")
        void shouldThrowIllegalArgumentWhenVotePriceCurrencyIsNotSupported() {
            // CAD is not in the service's currencyAllowedSpec — use widerSpec to construct the Money
            Money cadMoney = Money.of(DomainCurrency.CAD, 1000L, widerSpec);
            VotePrice cadVotePrice = VotePrice.create(cadMoney, 5, 1);

            assertThatThrownBy(() -> service.createPricingPolicy(editionId, eventId, cadVotePrice))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw DomainException when VotePrice violates business rules after policy creation")
        void shouldThrowDomainExceptionWhenVotePriceViolatesBusinessRulesAfterPolicyCreation() {
            // minQty(2) < stepQty(5) violates VotePriceSpecification
            VotePrice invalidVotePrice = VotePrice.create(validGbpMoney, 2, 5);

            assertThatThrownBy(() -> service.createPricingPolicy(editionId, eventId, invalidVotePrice))
                    .isInstanceOf(DomainException.class);
        }

        @Test
        @DisplayName("Should not invoke currencyConversionService for any allowed currency")
        void shouldNotInvokeCurrencyConversionServiceForAnyAllowedCurrency() {
            Money ngnMoney = Money.of(DomainCurrency.NGN, 50000L, currencyAllowedSpec);
            VotePrice ngnVotePrice = VotePrice.create(ngnMoney, 5, 1);

            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, ngnVotePrice);

            verifyNoInteractions(currencyConversionService);
            assertThat(policy.getPrice().getPrice().getCurrency()).isEqualTo(DomainCurrency.NGN);
        }

        @Test
        @DisplayName("Should throw NullPointerException when editionId is null")
        void shouldThrowNPEWhenEditionIdIsNull() {
            assertThatThrownBy(() -> service.createPricingPolicy(null, eventId, validVotePrice))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when eventId is null")
        void shouldThrowNPEWhenEventIdIsNull() {
            assertThatThrownBy(() -> service.createPricingPolicy(editionId, null, validVotePrice))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when votePrice is null")
        void shouldThrowNPEWhenVotePriceIsNull() {
            assertThatThrownBy(() -> service.createPricingPolicy(editionId, eventId, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== deletePricingPolicy ==========

    @Nested
    @DisplayName("deletePricingPolicy Tests")
    class DeletePricingPolicyTests {

        @Test
        @DisplayName("Should soft-delete an ACTIVE policy and return DELETED status")
        void shouldSoftDeleteActivePolicyAndReturnDeletedStatus() {
            PricingPolicy policy = freshPolicy();

            PricingPolicy result = service.deletePricingPolicy(policy);

            assertThat(result.getStatus()).isEqualTo(PricingPolicy.Status.DELETED);
        }

        @Test
        @DisplayName("Should record PriceRuleDeletedEvent when soft-deleting an ACTIVE policy")
        void shouldRecordPriceRuleDeletedEventWhenSoftDeletingActivePolicy() {
            PricingPolicy policy = freshPolicy();

            service.deletePricingPolicy(policy);

            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(PriceRuleDeletedEvent.class);
        }

        @Test
        @DisplayName("Should be idempotent and record no events when policy is already DELETED")
        void shouldBeIdempotentAndRecordNoEventsWhenPolicyIsAlreadyDeleted() {
            PricingPolicy policy = freshPolicy();
            service.deletePricingPolicy(policy);
            policy.pullUncommittedEvents(); // drain first delete event

            service.deletePricingPolicy(policy); // second call

            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DELETED);
            assertThat(policy.pullUncommittedEvents()).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.deletePricingPolicy(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== updateVotePriceAmount ==========

    @Nested
    @DisplayName("updateVotePriceAmount Tests")
    class UpdateVotePriceAmountTests {

        @Test
        @DisplayName("Should update price and record two events when new amount has same currency")
        void shouldUpdatePriceAndRecordTwoEventsWhenNewAmountHasSameCurrency() {
            PricingPolicy policy = freshPolicy();
            Money higherGbpMoney = Money.of(DomainCurrency.GBP, 2000L, currencyAllowedSpec);

            service.updateVotePriceAmount(policy, higherGbpMoney);

            verifyNoInteractions(currencyConversionService);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(2);
            assertThat(events).anyMatch(e -> e instanceof VotePriceUpdatedEvent);
            assertThat(events).anyMatch(e -> e instanceof PriceRuleUpdatedEvent);
        }

        @Test
        @DisplayName("Should update currency to USD when policy is in GBP and USD money is passed")
        void shouldUpdateCurrencyToUsdWhenPolicyIsInGbpAndUsdMoneyIsPassed() {
            PricingPolicy policy = freshPolicy(); // policy price is in GBP
            Money usdMoney = Money.of(DomainCurrency.USD, 1300L, currencyAllowedSpec);

            service.updateVotePriceAmount(policy, usdMoney);

            verifyNoInteractions(currencyConversionService);
            assertThat(policy.getPrice().getPrice().getCurrency()).isEqualTo(DomainCurrency.USD);
            assertThat(policy.getPrice().getPrice().getValue().longValue()).isEqualTo(1300L);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when new amount currency is not supported")
        void shouldThrowIllegalArgumentWhenNewAmountCurrencyIsNotSupported() {
            PricingPolicy policy = freshPolicy();
            Money cadMoney = Money.of(DomainCurrency.CAD, 1000L, widerSpec);

            assertThatThrownBy(() -> service.updateVotePriceAmount(policy, cadMoney))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.updateVotePriceAmount(null, validGbpMoney))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when newPriceAmount is null")
        void shouldThrowNPEWhenNewPriceAmountIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.updateVotePriceAmount(policy, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== updateVotePriceMinimumQuantity ==========

    @Nested
    @DisplayName("updateVotePriceMinimumQuantity Tests")
    class UpdateVotePriceMinimumQuantityTests {

        @Test
        @DisplayName("Should update minQty and record two events when new value is valid")
        void shouldUpdateMinQtyAndRecordTwoEventsWhenNewValueIsValid() {
            PricingPolicy policy = freshPolicy(); // minQty=5, stepQty=1

            service.updateVotePriceMinimumQuantity(policy, 10);

            assertThat(policy.getPrice().getMinQty()).isEqualTo(10);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(2);
            assertThat(events).anyMatch(e -> e instanceof VotePriceUpdatedEvent);
            assertThat(events).anyMatch(e -> e instanceof PriceRuleUpdatedEvent);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when newMinQty is zero")
        void shouldThrowIllegalArgumentWhenNewMinQtyIsZero() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.updateVotePriceMinimumQuantity(policy, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum quantity must be positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when newMinQty is negative")
        void shouldThrowIllegalArgumentWhenNewMinQtyIsNegative() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.updateVotePriceMinimumQuantity(policy, -3))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum quantity must be positive");
        }

        @Test
        @DisplayName("Should throw VotePriceCapException when updated minQty falls below stepQty")
        void shouldThrowVotePriceCapExceptionWhenUpdatedMinQtyFallsBelowStepQty() {
            // Create a policy with stepQty=3 so that minQty=2 violates the spec
            VotePrice votePriceStepThree = VotePrice.create(validGbpMoney, 5, 3);
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, votePriceStepThree);
            policy.pullUncommittedEvents();

            assertThatThrownBy(() -> service.updateVotePriceMinimumQuantity(policy, 2))
                    .isInstanceOf(VotePriceCapException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.updateVotePriceMinimumQuantity(null, 5))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== updateVotePriceStepQuantity ==========

    @Nested
    @DisplayName("updateVotePriceStepQuantity Tests")
    class UpdateVotePriceStepQuantityTests {

        @Test
        @DisplayName("Should update stepQty and record two events when new value is valid")
        void shouldUpdateStepQtyAndRecordTwoEventsWhenNewValueIsValid() {
            PricingPolicy policy = freshPolicy(); // minQty=5, stepQty=1

            service.updateVotePriceStepQuantity(policy, 3);

            assertThat(policy.getPrice().getStepQty()).isEqualTo(3);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(2);
            assertThat(events).anyMatch(e -> e instanceof VotePriceUpdatedEvent);
            assertThat(events).anyMatch(e -> e instanceof PriceRuleUpdatedEvent);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when newStepQty is zero")
        void shouldThrowIllegalArgumentWhenNewStepQtyIsZero() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.updateVotePriceStepQuantity(policy, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Step quantity must be positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when newStepQty is negative")
        void shouldThrowIllegalArgumentWhenNewStepQtyIsNegative() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.updateVotePriceStepQuantity(policy, -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Step quantity must be positive");
        }

        @Test
        @DisplayName("Should throw VotePriceCapException when updated stepQty exceeds minQty")
        void shouldThrowVotePriceCapExceptionWhenUpdatedStepQtyExceedsMinQty() {
            PricingPolicy policy = freshPolicy(); // minQty=5, stepQty=1

            // stepQty=10 > minQty=5 violates VotePriceSpecification
            assertThatThrownBy(() -> service.updateVotePriceStepQuantity(policy, 10))
                    .isInstanceOf(VotePriceCapException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.updateVotePriceStepQuantity(null, 2))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== setVotePriceCap ==========

    @Nested
    @DisplayName("setVotePriceCap Tests")
    class SetVotePriceCapTests {

        @Test
        @DisplayName("Should set cap and record two events when cap is valid")
        void shouldSetCapAndRecordTwoEventsWhenCapIsValid() {
            PricingPolicy policy = freshPolicy(); // no cap, minQty=5, stepQty=1

            service.setVotePriceCap(policy, 100);

            assertThat(policy.getPrice().getCap()).isPresent().contains(100);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(2);
            assertThat(events).anyMatch(e -> e instanceof VotePriceUpdatedEvent);
            assertThat(events).anyMatch(e -> e instanceof PriceRuleUpdatedEvent);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when cap is zero")
        void shouldThrowIllegalArgumentWhenCapIsZero() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.setVotePriceCap(policy, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cap must be positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when cap is negative")
        void shouldThrowIllegalArgumentWhenCapIsNegative() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.setVotePriceCap(policy, -10))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cap must be positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when cap is less than minQty")
        void shouldThrowIllegalArgumentWhenCapIsLessThanMinQty() {
            PricingPolicy policy = freshPolicy(); // minQty=5
            // VotePrice.withCap(3) throws because 3 < minQty(5)
            assertThatThrownBy(() -> service.setVotePriceCap(policy, 3))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cap must be greater than or equal to minQty");
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.setVotePriceCap(null, 100))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== removeVotePriceCap ==========

    @Nested
    @DisplayName("removeVotePriceCap Tests")
    class RemoveVotePriceCapTests {

        @Test
        @DisplayName("Should remove cap and record three events for a policy that has a cap")
        void shouldRemoveCapAndRecordThreeEventsForPolicyThatHasCap() {
            VotePrice votePriceWithCap = VotePrice.createWithCap(validGbpMoney, 5, 1, 100);
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, votePriceWithCap);
            policy.pullUncommittedEvents();

            service.removeVotePriceCap(policy);

            assertThat(policy.getPrice().getCap()).isEmpty();
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(3);
            assertThat(events).anyMatch(e -> e instanceof VotePriceCapRemovedEvent);
            assertThat(events).anyMatch(e -> e instanceof VotePriceUpdatedEvent);
            assertThat(events).anyMatch(e -> e instanceof PriceRuleUpdatedEvent);
        }

        @Test
        @DisplayName("Should be a no-op and record no events when policy has no cap")
        void shouldBeNoOpAndRecordNoEventsWhenPolicyHasNoCap() {
            PricingPolicy policy = freshPolicy(); // no cap

            service.removeVotePriceCap(policy);

            assertThat(policy.getPrice().getCap()).isEmpty();
            assertThat(policy.pullUncommittedEvents()).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.removeVotePriceCap(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== isValidVoteQuantity ==========

    @Nested
    @DisplayName("isValidVoteQuantity Tests")
    class IsValidVoteQuantityTests {

        @Test
        @DisplayName("Should return true for quantity that is valid within a cap")
        void shouldReturnTrueForQuantityThatIsValidWithinCap() {
            VotePrice votePriceWithCap = VotePrice.createWithCap(validGbpMoney, 5, 2, 100);
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, votePriceWithCap);
            policy.pullUncommittedEvents();

            assertThat(service.isValidVoteQuantity(policy, 10)).isTrue(); // 10>=5, 10%2==0, 10<=100
        }

        @Test
        @DisplayName("Should return true for valid quantity when no cap is configured")
        void shouldReturnTrueForValidQuantityWhenNoCapIsConfigured() {
            PricingPolicy policy = freshPolicy(); // minQty=5, stepQty=1, no cap

            assertThat(service.isValidVoteQuantity(policy, 50)).isTrue();
        }

        @Test
        @DisplayName("Should return false when quantity is below minimum quantity")
        void shouldReturnFalseWhenQuantityIsBelowMinimumQuantity() {
            PricingPolicy policy = freshPolicy(); // minQty=5

            assertThat(service.isValidVoteQuantity(policy, 3)).isFalse();
        }

        @Test
        @DisplayName("Should return false when quantity is not a multiple of step quantity")
        void shouldReturnFalseWhenQuantityIsNotMultipleOfStepQuantity() {
            VotePrice votePriceStepThree = VotePrice.create(validGbpMoney, 3, 3);
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, votePriceStepThree);
            policy.pullUncommittedEvents();

            assertThat(service.isValidVoteQuantity(policy, 7)).isFalse(); // 7 % 3 != 0
        }

        @Test
        @DisplayName("Should return false when quantity exceeds the cap")
        void shouldReturnFalseWhenQuantityExceedsCap() {
            VotePrice votePriceWithCap = VotePrice.createWithCap(validGbpMoney, 5, 1, 50);
            PricingPolicy policy = service.createPricingPolicy(editionId, eventId, votePriceWithCap);
            policy.pullUncommittedEvents();

            assertThat(service.isValidVoteQuantity(policy, 60)).isFalse();
        }

        @Test
        @DisplayName("Should return false when VotePrice configuration itself violates the spec")
        void shouldReturnFalseWhenVotePriceConfigurationViolatesSpec() {
            // Bypass service.createPricingPolicy (which validates) to build a policy with a bad VotePrice
            VotePrice badVotePrice = VotePrice.create(validGbpMoney, 2, 5); // minQty < stepQty
            PricingPolicy badPolicy = PricingPolicy.create(
                    new PricingPolicyId(UUID.randomUUID()), editionId, eventId, badVotePrice);
            badPolicy.pullUncommittedEvents();

            assertThat(service.isValidVoteQuantity(badPolicy, 10)).isFalse();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.isValidVoteQuantity(null, 10))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== applyCoupon ==========

    @Nested
    @DisplayName("applyCoupon Tests")
    class ApplyCouponTests {

        @Test
        @DisplayName("Should call redeemCoupon, apply coupon to policy, and record PromoAppliedToPriceEvent")
        void shouldCallRedeemCouponApplyCouponToPolicyAndRecordEvent() {
            PricingPolicy policy = freshPolicy();
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);

            when(promotionApplicationService.redeemCoupon(coupon)).thenReturn(coupon);

            service.applyCoupon(policy, coupon);

            verify(promotionApplicationService).redeemCoupon(coupon);
            assertThat(policy.getAppliedCoupon()).isPresent();
            assertThat(policy.getAppliedCoupon().get()).isEqualTo(coupon.getId());
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(PromoAppliedToPriceEvent.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            assertThatThrownBy(() -> service.applyCoupon(null, coupon))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNPEWhenCouponIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.applyCoupon(policy, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== removeCoupon ==========

    @Nested
    @DisplayName("removeCoupon Tests")
    class RemoveCouponTests {

        @Test
        @DisplayName("Should call forfeitCoupon and remove the coupon from the policy")
        void shouldCallForfeitCouponAndRemoveCouponFromPolicy() {
            PricingPolicy policy = freshPolicy();
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            policy.applyCoupon(coupon.getId()); // attach coupon directly on the aggregate
            policy.pullUncommittedEvents();

            when(promotionApplicationService.forfeitCoupon(coupon)).thenReturn(coupon);

            service.removeCoupon(policy, coupon);

            verify(promotionApplicationService).forfeitCoupon(coupon);
            assertThat(policy.getAppliedCoupon()).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            assertThatThrownBy(() -> service.removeCoupon(null, coupon))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== activateCoupon ==========

    @Nested
    @DisplayName("activateCoupon Tests")
    class ActivateCouponTests {

        @Test
        @DisplayName("Should call activateCoupon on promotionService and return CouponPolicyOperationResult")
        void shouldCallActivateCouponOnPromotionServiceAndReturnResult() {
            PricingPolicy policy = freshPolicy();
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            policy.applyCoupon(coupon.getId());
            policy.pullUncommittedEvents();

            when(promotionApplicationService.activateCoupon(coupon)).thenReturn(coupon);

            CouponPolicyOperationResult result = service.activateCoupon(policy, coupon);

            verify(promotionApplicationService).activateCoupon(coupon);
            assertThat(result.coupon()).isEqualTo(coupon);
            assertThat(result.policy()).isEqualTo(policy);
        }

        @Test
        @DisplayName("Should throw IllegalStateException when no coupon is applied to the policy")
        void shouldThrowIllegalStateWhenNoCouponIsAppliedToPolicy() {
            PricingPolicy policy = freshPolicy(); // no coupon applied
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);

            assertThatThrownBy(() -> service.activateCoupon(policy, coupon))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("No coupon applied to activate");
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            assertThatThrownBy(() -> service.activateCoupon(null, coupon))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== deactivateCoupon ==========

    @Nested
    @DisplayName("deactivateCoupon Tests")
    class DeactivateCouponTests {

        @Test
        @DisplayName("Should call deactivateCoupon on promotionService and return CouponPolicyOperationResult")
        void shouldCallDeactivateCouponOnPromotionServiceAndReturnResult() {
            PricingPolicy policy = freshPolicy();
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            policy.applyCoupon(coupon.getId());
            policy.pullUncommittedEvents();

            when(promotionApplicationService.deactivateCoupon(coupon)).thenReturn(coupon);

            CouponPolicyOperationResult result = service.deactivateCoupon(policy, coupon);

            verify(promotionApplicationService).deactivateCoupon(coupon);
            assertThat(result.coupon()).isEqualTo(coupon);
            assertThat(result.policy()).isEqualTo(policy);
        }

        @Test
        @DisplayName("Should throw IllegalStateException when no coupon is applied to the policy")
        void shouldThrowIllegalStateWhenNoCouponIsAppliedToPolicy() {
            PricingPolicy policy = freshPolicy();
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);

            assertThatThrownBy(() -> service.deactivateCoupon(policy, coupon))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("No coupon applied to deactivate");
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            assertThatThrownBy(() -> service.deactivateCoupon(null, coupon))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== createCouponAndApplyCoupon ==========

    @Nested
    @DisplayName("createCouponAndApplyCoupon Tests")
    class CreateCouponAndApplyCouponTests {

        private final Date startDate = new Date(System.currentTimeMillis() - 86400000L);
        private final Date endDate = new Date(System.currentTimeMillis() + 86400000L * 30);
        private final List<DomainCurrency> allowedCurrencies = List.of(DomainCurrency.GBP);

        @Test
        @DisplayName("Should delegate to promotionService and apply the created coupon to the policy")
        void shouldDelegateToPromotionServiceAndApplyCreatedCouponToPolicy() {
            PricingPolicy policy = freshPolicy();
            Coupons createdCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, Integer.MAX_VALUE);

            when(promotionApplicationService.createCouponWithConfiguration(
                    eq("SUMMER2024"), eq("SUMMER SALE!"), eq(CouponPromoType.PERCENTAGE),
                    eq(Optional.empty()), eq(Optional.of(20.0)),
                    eq(Optional.of(startDate)), eq(Optional.of(endDate)),
                    eq(Integer.MAX_VALUE), eq(allowedCurrencies)
            )).thenReturn(createdCoupon);
            when(promotionApplicationService.redeemCoupon(createdCoupon)).thenReturn(createdCoupon);

            PricingPolicy result = service.createCouponAndApplyCoupon(
                    policy, "SUMMER2024", "SUMMER SALE!", 20.0, startDate, endDate, allowedCurrencies);

            verify(promotionApplicationService).createCouponWithConfiguration(
                    eq("SUMMER2024"), eq("SUMMER SALE!"), eq(CouponPromoType.PERCENTAGE),
                    eq(Optional.empty()), eq(Optional.of(20.0)),
                    eq(Optional.of(startDate)), eq(Optional.of(endDate)),
                    eq(Integer.MAX_VALUE), eq(allowedCurrencies));
            assertThat(result.getAppliedCoupon()).isPresent();
        }

        @Test
        @DisplayName("Should throw NullPointerException when couponCode is null")
        void shouldThrowNPEWhenCouponCodeIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.createCouponAndApplyCoupon(
                    policy, null, "SUMMER SALE!", 20.0, startDate, endDate, allowedCurrencies))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when couponName is null")
        void shouldThrowNPEWhenCouponNameIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.createCouponAndApplyCoupon(
                    policy, "SUMMER2024", null, 20.0, startDate, endDate, allowedCurrencies))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.createCouponAndApplyCoupon(
                    null, "SUMMER2024", "SUMMER SALE!", 20.0, startDate, endDate, allowedCurrencies))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when percentOff is null")
        void shouldThrowNPEWhenPercentOffIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.createCouponAndApplyCoupon(
                    policy, "SUMMER2024", "SUMMER SALE!", null, startDate, endDate, allowedCurrencies))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when startDate is null")
        void shouldThrowNPEWhenStartDateIsNull() {
            PricingPolicy policy = freshPolicy();
            assertThatThrownBy(() -> service.createCouponAndApplyCoupon(
                    policy, "SUMMER2024", "SUMMER SALE!", 20.0, null, endDate, allowedCurrencies))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== activatePricingPolicy ==========

    @Nested
    @DisplayName("activatePricingPolicy Tests")
    class ActivatePricingPolicyTests {

        @Test
        @DisplayName("Should return unchanged ACTIVE policy and record no events when policy is already ACTIVE")
        void shouldReturnUnchangedActivePolicyAndRecordNoEventsWhenAlreadyActive() {
            PricingPolicy policy = freshPolicy(); // ACTIVE

            PricingPolicy result = service.activatePricingPolicy(policy);

            // reactivate() is a no-op when status is already ACTIVE
            assertThat(result.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
            assertThat(policy.pullUncommittedEvents()).isEmpty();
        }

        @Test
        @DisplayName("Should reactivate a DEACTIVATED policy to ACTIVE and record an event")
        void shouldReactivateDeactivatedPolicyToActive() {
            PricingPolicy policy = freshPolicy();
            service.deactivatePricingPolicy(policy);
            policy.pullUncommittedEvents();

            PricingPolicy result = service.activatePricingPolicy(policy);

            assertThat(result.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
            assertThat(policy.pullUncommittedEvents()).isNotEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.activatePricingPolicy(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== deactivatePricingPolicy ==========

    @Nested
    @DisplayName("deactivatePricingPolicy Tests")
    class DeactivatePricingPolicyTests {

        @Test
        @DisplayName("Should deactivate an ACTIVE policy and record PriceRuleDeactivatedEvent")
        void shouldDeactivateActivePolicyAndRecordPriceRuleDeactivatedEvent() {
            PricingPolicy policy = freshPolicy();

            service.deactivatePricingPolicy(policy);

            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DEACTIVATED);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(PriceRuleDeactivatedEvent.class);
        }

        @Test
        @DisplayName("Should be idempotent and record no events when policy is already DEACTIVATED")
        void shouldBeIdempotentAndRecordNoEventsWhenPolicyIsAlreadyDeactivated() {
            PricingPolicy policy = freshPolicy();
            service.deactivatePricingPolicy(policy);
            policy.pullUncommittedEvents(); // drain first event

            service.deactivatePricingPolicy(policy); // second call

            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DEACTIVATED);
            assertThat(policy.pullUncommittedEvents()).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.deactivatePricingPolicy(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== recoverPricingPolicy ==========

    @Nested
    @DisplayName("recoverPricingPolicy Tests")
    class RecoverPricingPolicyTests {

        @Test
        @DisplayName("Should recover a DELETED policy to DEACTIVATED status and record a PriceRuleUpdatedEvent")
        void shouldRecoverDeletedPolicyToDeactivatedStatusAndRecordEvent() {
            PricingPolicy policy = freshPolicy();
            service.deletePricingPolicy(policy);
            policy.pullUncommittedEvents();

            service.recoverPricingPolicy(policy);

            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.DEACTIVATED);
            List<DomainEvent> events = policy.pullUncommittedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(PriceRuleUpdatedEvent.class);
        }

        @Test
        @DisplayName("Should be a no-op and record no events when recovering a non-DELETED policy")
        void shouldBeNoOpAndRecordNoEventsWhenRecoveringNonDeletedPolicy() {
            PricingPolicy policy = freshPolicy(); // ACTIVE

            service.recoverPricingPolicy(policy);

            assertThat(policy.getStatus()).isEqualTo(PricingPolicy.Status.ACTIVE);
            assertThat(policy.pullUncommittedEvents()).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when policy is null")
        void shouldThrowNPEWhenPolicyIsNull() {
            assertThatThrownBy(() -> service.recoverPricingPolicy(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
