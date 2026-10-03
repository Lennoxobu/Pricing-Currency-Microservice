package dev.golibe_fx.pricing_currency_microservice.domain.Entity;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.event.PromoUpdatedEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive test suite for Coupons entity.
 *
 * Tests the Coupons entity following DDD principles with focus on
 * identity, factory methods (createNew/rehydrate), domain events,
 * builder methods, and lifecycle operations (activate/deactivate).
 * Repository concerns belong to the application layer and are not tested here.
 *
 * @see Coupons
 * @see CouponPromoType
 * @see CouponId
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Coupons Entity Tests")
public class CouponsTest {

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));

    private static final String VALID_CODE = "SAVE20ab";
    private static final String VALID_NAME = "20% Discount";
    private static final CouponPromoType VALID_TYPE = CouponPromoType.PERCENTAGE;
    private static final int VALID_MAX_USERS = 100;
    private static final int VALID_TIMES_USED = 5;
    private static final List<DomainCurrency> VALID_CURRENCIES =
            List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN);

    private Money validAmountOff;
    private Date validStartDate;
    private Date validEndDate;

    @BeforeEach
    void setUp() {
        validAmountOff = Money.of(DomainCurrency.GBP, 2000L, currencyAllowedSpec);
        validStartDate = new Date();
        validEndDate = new Date(System.currentTimeMillis() + 86400000L);
    }

    // --- createNew factory method ---

    @Test
    @DisplayName("Should create Coupons using createNew factory method with defaults")
    void shouldCreateCouponsUsingFactoryMethod() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        assertThat(coupon.getId()).isNotNull();
        assertThat(coupon.getCode()).isEqualTo(VALID_CODE);
        assertThat(coupon.getName()).isEqualTo(VALID_NAME);
        assertThat(coupon.getType()).isEqualTo(VALID_TYPE);
        assertThat(coupon.getMax_users()).isEqualTo(VALID_MAX_USERS);
        assertThat(coupon.getTimes_used()).isZero();
        assertThat(coupon.isActive()).isFalse();
        assertThat(coupon.getAmountOff()).isEmpty();
        assertThat(coupon.getPercentOff()).isEmpty();
        assertThat(coupon.getStart_date()).isEmpty();
        assertThat(coupon.getEnd_date()).isEmpty();
        assertThat(coupon.getCurrencies_allowed()).isNull();
    }

    @Test
    @DisplayName("Should generate unique IDs for each createNew call")
    void shouldGenerateUniqueIdForEachNewCoupon() {
        Coupons coupon1 = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        Coupons coupon2 = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        assertThat(coupon1.getId()).isNotEqualTo(coupon2.getId());
    }

    @Test
    @DisplayName("Should throw NullPointerException when code is null")
    void shouldThrowNullPointerExceptionWhenCodeIsNull() {
        assertThatThrownBy(() -> Coupons.createNew(null, VALID_NAME, VALID_TYPE, VALID_MAX_USERS))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should throw NullPointerException when name is null")
    void shouldThrowNullPointerExceptionWhenNameIsNull() {
        assertThatThrownBy(() -> Coupons.createNew(VALID_CODE, null, VALID_TYPE, VALID_MAX_USERS))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should throw NullPointerException when type is null")
    void shouldThrowNullPointerExceptionWhenTypeIsNull() {
        assertThatThrownBy(() -> Coupons.createNew(VALID_CODE, VALID_NAME, null, VALID_MAX_USERS))
                .isInstanceOf(NullPointerException.class);
    }

    // --- rehydrate factory method ---

    @Test
    @DisplayName("Should rehydrate Coupons entity from repository data with all fields")
    void shouldRehydrateCouponFromRepositoryData() {
        CouponId knownId = new CouponId(UUID.randomUUID());
        Optional<Money> amountOff = Optional.of(validAmountOff);
        Optional<Double> percentOff = Optional.of(20.0);
        Optional<Date> startDate = Optional.of(validStartDate);
        Optional<Date> endDate = Optional.of(validEndDate);
        Instant createdAt = Instant.parse("2025-01-01T00:00:00Z");
        Instant updatedAt = Instant.parse("2025-06-01T00:00:00Z");

        Coupons coupon = Coupons.rehydrate(
                knownId, VALID_CODE, VALID_NAME, VALID_TYPE,
                amountOff, percentOff, startDate, endDate,
                VALID_MAX_USERS, VALID_TIMES_USED, VALID_CURRENCIES, true,
                createdAt, updatedAt
        );

        assertThat(coupon.getId()).isEqualTo(knownId);
        assertThat(coupon.getCode()).isEqualTo(VALID_CODE);
        assertThat(coupon.getName()).isEqualTo(VALID_NAME);
        assertThat(coupon.getType()).isEqualTo(VALID_TYPE);
        assertThat(coupon.getAmountOff()).isEqualTo(amountOff);
        assertThat(coupon.getPercentOff()).isEqualTo(percentOff);
        assertThat(coupon.getStart_date()).isEqualTo(startDate);
        assertThat(coupon.getEnd_date()).isEqualTo(endDate);
        assertThat(coupon.getMax_users()).isEqualTo(VALID_MAX_USERS);
        assertThat(coupon.getTimes_used()).isEqualTo(VALID_TIMES_USED);
        assertThat(coupon.getCurrencies_allowed()).isEqualTo(VALID_CURRENCIES);
        assertThat(coupon.isActive()).isTrue();
        assertThat(coupon.getCreatedAt()).isEqualTo(createdAt);
        assertThat(coupon.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    @DisplayName("Should rehydrate Coupons with no uncommitted events")
    void shouldRehydrateCouponWithNoUncommittedEvents() {
        CouponId knownId = new CouponId(UUID.randomUUID());

        Coupons coupon = Coupons.rehydrate(
                knownId, VALID_CODE, VALID_NAME, VALID_TYPE,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                VALID_MAX_USERS, 0, VALID_CURRENCIES, false,
                Instant.now(), Instant.now()
        );

        assertThat(coupon.pullUncommittedEvents()).isEmpty();
    }

    // --- with* builder methods ---

    @Test
    @DisplayName("Should create Coupons with all fields set via builder methods")
    void shouldCreateCouponsWithAllParameters() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withAmountOff(validAmountOff)
                .withActiveStatus(true)
                .withPercentOff(20.0)
                .withStartDate(validStartDate)
                .withEndDate(validEndDate)
                .withAllowedCurrencies(VALID_CURRENCIES)
                .withTimesUsed(VALID_TIMES_USED);

        assertThat(coupon.getCode()).isEqualTo(VALID_CODE);
        assertThat(coupon.getName()).isEqualTo(VALID_NAME);
        assertThat(coupon.getType()).isEqualTo(VALID_TYPE);
        assertThat(coupon.getAmountOff()).isPresent().contains(validAmountOff);
        assertThat(coupon.getPercentOff()).isPresent().contains(20.0);
        assertThat(coupon.getStart_date()).isPresent().contains(validStartDate);
        assertThat(coupon.getEnd_date()).isPresent().contains(validEndDate);
        assertThat(coupon.getMax_users()).isEqualTo(VALID_MAX_USERS);
        assertThat(coupon.getTimes_used()).isEqualTo(VALID_TIMES_USED);
        assertThat(coupon.getCurrencies_allowed()).isEqualTo(VALID_CURRENCIES);
        assertThat(coupon.isActive()).isTrue();
    }

    @Test
    @DisplayName("Should update amount off via withAmountOff")
    void shouldUpdateAmountOff() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withAmountOff(validAmountOff);

        assertThat(coupon.getAmountOff()).isPresent().contains(validAmountOff);
    }

    @Test
    @DisplayName("Should update percent off via withPercentOff")
    void shouldUpdatePercentOff() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withPercentOff(25.0);

        assertThat(coupon.getPercentOff()).isPresent().contains(25.0);
    }

    @Test
    @DisplayName("Should update start date via withStartDate")
    void shouldUpdateStartDate() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withStartDate(validStartDate);

        assertThat(coupon.getStart_date()).isPresent().contains(validStartDate);
    }

    @Test
    @DisplayName("Should update end date via withEndDate")
    void shouldUpdateEndDate() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withEndDate(validEndDate);

        assertThat(coupon.getEnd_date()).isPresent().contains(validEndDate);
    }

    @Test
    @DisplayName("Should update allowed currencies via withAllowedCurrencies")
    void shouldUpdateAllowedCurrencies() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        List<DomainCurrency> newCurrencies = List.of(DomainCurrency.NGN);

        coupon.withAllowedCurrencies(newCurrencies);

        assertThat(coupon.getCurrencies_allowed()).isEqualTo(newCurrencies);
    }

    @Test
    @DisplayName("Should update active status via withActiveStatus")
    void shouldUpdateActiveStatus() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withActiveStatus(true);
        assertThat(coupon.isActive()).isTrue();

        coupon.withActiveStatus(false);
        assertThat(coupon.isActive()).isFalse();
    }

    @Test
    @DisplayName("Should update times used via withTimesUsed")
    void shouldUpdateTimesUsed() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        coupon.withTimesUsed(10);

        assertThat(coupon.getTimes_used()).isEqualTo(10);
    }

    @Test
    @DisplayName("Should support method chaining")
    void shouldSupportMethodChaining() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withAmountOff(validAmountOff)
                .withPercentOff(15.0)
                .withActiveStatus(true)
                .withTimesUsed(3)
                .withAllowedCurrencies(VALID_CURRENCIES);

        assertThat(coupon.getAmountOff()).isPresent().contains(validAmountOff);
        assertThat(coupon.getPercentOff()).isPresent().contains(15.0);
        assertThat(coupon.isActive()).isTrue();
        assertThat(coupon.getTimes_used()).isEqualTo(3);
        assertThat(coupon.getCurrencies_allowed()).isEqualTo(VALID_CURRENCIES);
    }

    @Test
    @DisplayName("Should handle null optional parameters gracefully in createNew defaults")
    void shouldHandleNullOptionalParametersGracefully() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withAllowedCurrencies(VALID_CURRENCIES)
                .withTimesUsed(VALID_TIMES_USED)
                .withActiveStatus(true);

        assertThat(coupon.getAmountOff()).isEmpty();
        assertThat(coupon.getPercentOff()).isEmpty();
        assertThat(coupon.getStart_date()).isEmpty();
        assertThat(coupon.getEnd_date()).isEmpty();
    }

    // --- activateCoupon / deactivateCoupon lifecycle ---

    @Test
    @DisplayName("Should activate inactive coupon and record events")
    void shouldActivateCouponAndRecordEvents() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        coupon.pullUncommittedEvents();

        coupon.activateCoupon();

        assertThat(coupon.isActive()).isTrue();

        List<DomainEvent> events = coupon.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events).allMatch(e -> e instanceof PromoUpdatedEvent);
    }

    @Test
    @DisplayName("Should deactivate active coupon and record events")
    void shouldDeactivateCouponAndRecordEvents() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withActiveStatus(true);
        coupon.pullUncommittedEvents();

        coupon.deactivateCoupon();

        assertThat(coupon.isActive()).isFalse();

        List<DomainEvent> events = coupon.pullUncommittedEvents();
        assertThat(events).hasSize(2);
        assertThat(events).allMatch(e -> e instanceof PromoUpdatedEvent);
    }

    @Test
    @DisplayName("Should not activate coupon if already active")
    void shouldNotActivateCouponIfAlreadyActive() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withActiveStatus(true);
        coupon.pullUncommittedEvents();

        coupon.activateCoupon();

        assertThat(coupon.isActive()).isTrue();
        assertThat(coupon.pullUncommittedEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should not deactivate coupon if already inactive")
    void shouldNotDeactivateCouponIfAlreadyInactive() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        coupon.pullUncommittedEvents();

        coupon.deactivateCoupon();

        assertThat(coupon.isActive()).isFalse();
        assertThat(coupon.pullUncommittedEvents()).isEmpty();
    }

    // --- Domain events ---

    @Test
    @DisplayName("Should record PromoUpdatedEvent when updating a field")
    void shouldRecordPromoUpdatedEventOnFieldUpdate() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        coupon.pullUncommittedEvents();

        coupon.withAmountOff(validAmountOff);

        List<DomainEvent> events = coupon.pullUncommittedEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PromoUpdatedEvent.class);

        PromoUpdatedEvent event = (PromoUpdatedEvent) events.get(0);
        assertThat(event.getPromoId()).isEqualTo(coupon.getId().toString());
        assertThat(event.getPromoName()).isEqualTo(VALID_NAME);
    }

    @Test
    @DisplayName("Should clear uncommitted events after pulling")
    void shouldClearUncommittedEventsAfterPulling() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);
        coupon.withAmountOff(validAmountOff);

        List<DomainEvent> firstPull = coupon.pullUncommittedEvents();
        List<DomainEvent> secondPull = coupon.pullUncommittedEvents();

        assertThat(firstPull).isNotEmpty();
        assertThat(secondPull).isEmpty();
    }

    // --- equals / hashCode / toString ---

    @Test
    @DisplayName("Should implement equals based on entity identity")
    void shouldImplementEqualsCorrectly() {
        CouponId sharedId = new CouponId(UUID.randomUUID());

        Coupons sameIdentity1 = Coupons.rehydrate(
                sharedId, VALID_CODE, VALID_NAME, VALID_TYPE,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                VALID_MAX_USERS, 0, VALID_CURRENCIES, false,
                Instant.now(), Instant.now()
        );
        Coupons sameIdentity2 = Coupons.rehydrate(
                sharedId, VALID_CODE, VALID_NAME, VALID_TYPE,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                VALID_MAX_USERS, 0, VALID_CURRENCIES, false,
                Instant.now(), Instant.now()
        );
        Coupons differentIdentity = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS);

        assertThat(sameIdentity1).isEqualTo(sameIdentity2);
        assertThat(sameIdentity1).isNotEqualTo(differentIdentity);
        assertThat(sameIdentity1).isNotEqualTo(null);
        assertThat(sameIdentity1).isNotEqualTo(new Object());
    }

    @Test
    @DisplayName("Should implement hashCode consistently with equals")
    void shouldImplementHashCodeCorrectly() {
        CouponId sharedId = new CouponId(UUID.randomUUID());

        Coupons coupon1 = Coupons.rehydrate(
                sharedId, VALID_CODE, VALID_NAME, VALID_TYPE,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                VALID_MAX_USERS, 0, VALID_CURRENCIES, false,
                Instant.now(), Instant.now()
        );
        Coupons coupon2 = Coupons.rehydrate(
                sharedId, VALID_CODE, VALID_NAME, VALID_TYPE,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                VALID_MAX_USERS, 0, VALID_CURRENCIES, false,
                Instant.now(), Instant.now()
        );

        assertThat(coupon1.hashCode()).isEqualTo(coupon2.hashCode());
    }

    @Test
    @DisplayName("Should implement toString with key fields")
    void shouldImplementToStringCorrectly() {
        Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, VALID_TYPE, VALID_MAX_USERS)
                .withActiveStatus(true)
                .withTimesUsed(VALID_TIMES_USED);

        String result = coupon.toString();

        assertThat(result)
                .contains("Coupons{")
                .contains("code='" + VALID_CODE + "'")
                .contains("name='" + VALID_NAME + "'")
                .contains("type=" + VALID_TYPE)
                .contains("isActive=true")
                .contains("times_used=" + VALID_TIMES_USED)
                .contains("max_users=" + VALID_MAX_USERS);
    }

    @Test
    @DisplayName("Should handle all coupon promo types")
    void shouldHandleAllCouponTypes() {
        for (CouponPromoType type : CouponPromoType.values()) {
            Coupons coupon = Coupons.createNew(VALID_CODE, VALID_NAME, type, VALID_MAX_USERS);
            assertThat(coupon.getType()).isEqualTo(type);
        }
    }
}
