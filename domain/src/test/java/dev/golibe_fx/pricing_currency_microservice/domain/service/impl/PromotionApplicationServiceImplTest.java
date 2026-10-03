package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PromoNotValidException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CouponValidSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Comprehensive test suite for PromotionApplicationServiceImpl.
 *
 * Tests are isolated to the orchestration behaviour of PromotionApplicationServiceImpl.
 * Real domain objects (Coupons, Money, CouponValidSpecification, CurrencyAllowedSpecification)
 * are used as mandated by CLAUDE.md. Only the CurrencyConversionService infrastructure port
 * is mocked; its conversion math is covered by CurrencyConversionImplTest.
 *
 * CouponValidSpecification rules applied in these tests:
 *  - Code: ≥5 letters AND ≥2 digits (e.g. "SUMMER2024")
 *  - Name: ≥3 chars from [A-Za-z0-9%! ] (e.g. "SUMMER SALE!")
 *  - times_used < max_users
 *  - start_date: if present, must not be in the future
 *  - end_date: if present, must not be in the past
 *
 * calculateDiscount returns the price AFTER discount (baseAmount - discountOff), not the
 * discount amount itself. Tests assert the post-discount value accordingly.
 *
 * @see PromotionApplicationServiceImpl
 * @see dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PromotionApplicationServiceImpl Tests")
public class PromotionApplicationServiceImplTest {

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));
    private final CouponValidSpecification couponValidSpec = new CouponValidSpecification();

    @Mock private CurrencyConversionService currencyConversionService;

    private PromotionApplicationServiceImpl service;

    private Money gbpMoney;
    private Coupons validSpecCoupon;   // passes spec, inactive
    private Coupons activeValidCoupon; // passes spec, active

    @BeforeEach
    void setUp() {
        service = new PromotionApplicationServiceImpl(couponValidSpec, currencyConversionService, currencyAllowedSpec);

        gbpMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);

        // "SUMMER2024" → 6 letters + 4 digits ✓; "SUMMER SALE!" ≥ 3 valid chars ✓
        // times_used(10) < max_users(100) ✓; dates bracket today ✓
        validSpecCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                .withPercentOff(20.0)
                .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                .withTimesUsed(10);
        validSpecCoupon.pullUncommittedEvents();

        activeValidCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                .withPercentOff(20.0)
                .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                .withTimesUsed(10)
                .withActiveStatus(true);
        activeValidCoupon.pullUncommittedEvents();
    }

    // ========== Constructor ==========

    @Nested
    @DisplayName("Constructor")
    class ConstructorTests {

        @Test
        @DisplayName("Should construct successfully with valid dependencies")
        void shouldConstructSuccessfullyWithValidDependencies() {
            assertThatCode(() -> new PromotionApplicationServiceImpl(
                    couponValidSpec, currencyConversionService, currencyAllowedSpec))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should throw NullPointerException when couponValidSpec is null")
        void shouldThrowNullPointerExceptionWhenCouponValidSpecIsNull() {
            assertThatThrownBy(() -> new PromotionApplicationServiceImpl(
                    null, currencyConversionService, currencyAllowedSpec))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when currencyConversionService is null")
        void shouldThrowNullPointerExceptionWhenCurrencyConversionServiceIsNull() {
            assertThatThrownBy(() -> new PromotionApplicationServiceImpl(
                    couponValidSpec, null, currencyAllowedSpec))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when currencyAllowedSpec is null")
        void shouldThrowNullPointerExceptionWhenCurrencyAllowedSpecIsNull() {
            assertThatThrownBy(() -> new PromotionApplicationServiceImpl(
                    couponValidSpec, currencyConversionService, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== createCoupon ==========

    @Nested
    @DisplayName("createCoupon")
    class CreateCouponTests {

        @Test
        @DisplayName("Should create an inactive coupon with the correct fields")
        void shouldCreateInactiveCouponWithCorrectFields() {
            Coupons result = service.createCoupon("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);

            assertThat(result.getCode()).isEqualTo("SUMMER2024");
            assertThat(result.getName()).isEqualTo("SUMMER SALE!");
            assertThat(result.getType()).isEqualTo(CouponPromoType.PERCENTAGE);
            assertThat(result.getMax_users()).isEqualTo(100);
            assertThat(result.isActive()).isFalse();
        }

        @Test
        @DisplayName("Should trim leading and trailing whitespace from code and name")
        void shouldTrimWhitespaceFromCodeAndName() {
            Coupons result = service.createCoupon("  SUMMER2024  ", "  SUMMER SALE!  ", CouponPromoType.PERCENTAGE, 100);

            assertThat(result.getCode()).isEqualTo("SUMMER2024");
            assertThat(result.getName()).isEqualTo("SUMMER SALE!");
        }

        @Test
        @DisplayName("Should throw PromoNotValidException when coupon code fails the spec pattern")
        void shouldThrowPromoNotValidExceptionWhenCouponCodeFailsSpec() {
            // "SAVE20" has only 4 letters — spec requires ≥5
            assertThatThrownBy(() -> service.createCoupon("SAVE20", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100))
                    .isInstanceOf(PromoNotValidException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when code is null")
        void shouldThrowNullPointerExceptionWhenCodeIsNull() {
            assertThatThrownBy(() -> service.createCoupon(null, "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when name is null")
        void shouldThrowNullPointerExceptionWhenNameIsNull() {
            assertThatThrownBy(() -> service.createCoupon("SUMMER2024", null, CouponPromoType.PERCENTAGE, 100))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when type is null")
        void shouldThrowNullPointerExceptionWhenTypeIsNull() {
            assertThatThrownBy(() -> service.createCoupon("SUMMER2024", "SUMMER SALE!", null, 100))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== createCouponWithConfiguration ==========

    @Nested
    @DisplayName("createCouponWithConfiguration")
    class CreateCouponWithConfigurationTests {

        @Test
        @DisplayName("Should create a fully configured coupon when all parameters are valid")
        void shouldCreateFullyConfiguredCouponWhenAllParametersAreValid() {
            Date start = new Date(System.currentTimeMillis() - 86400000L);
            Date end   = new Date(System.currentTimeMillis() + 86400000L);

            // Coupons.withAmountOff(null) uses Optional.of(null) internally — always pass non-null amountOff
            Coupons result = service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.of(gbpMoney), Optional.of(20.0),
                    Optional.of(start), Optional.of(end),
                    100, List.of(DomainCurrency.GBP, DomainCurrency.USD));

            assertThat(result.getCode()).isEqualTo("SUMMER2024");
            assertThat(result.getPercentOff()).isPresent().contains(20.0);
            assertThat(result.getAmountOff()).isPresent();
        }

        @Test
        @DisplayName("Should create coupon with both amountOff and percentOff when both are provided")
        void shouldCreateCouponWithBothDiscountTypesWhenProvided() {
            // Coupons.withAmountOff/withStartDate/withEndDate use Optional.of internally — always pass non-null
            Date start = new Date(System.currentTimeMillis() - 86400000L);
            Date end   = new Date(System.currentTimeMillis() + 86400000L);

            Coupons result = service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.of(gbpMoney), Optional.of(15.0),
                    Optional.of(start), Optional.of(end),
                    100, List.of(DomainCurrency.GBP));

            assertThat(result.getPercentOff()).isPresent().contains(15.0);
            assertThat(result.getAmountOff()).isPresent();
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when any currency in the list is not allowed")
        void shouldThrowIllegalArgumentExceptionWhenCurrencyIsNotAllowed() {
            assertThatThrownBy(() -> service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.empty(), Optional.of(20.0),
                    Optional.empty(), Optional.empty(),
                    100, List.of(DomainCurrency.GBP, DomainCurrency.CAD)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw PromoNotValidException when spec fails on resulting coupon")
        void shouldThrowPromoNotValidExceptionWhenSpecFails() {
            // Past end date causes spec to fail; amountOff must be non-null to avoid NPE in withAmountOff
            Date pastDate = new Date(System.currentTimeMillis() - 86400000L);
            assertThatThrownBy(() -> service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.of(gbpMoney), Optional.of(20.0),
                    Optional.of(new Date(System.currentTimeMillis() - 172800000L)),
                    Optional.of(pastDate),
                    100, List.of()))
                    .isInstanceOf(PromoNotValidException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when code is null")
        void shouldThrowNullPointerExceptionWhenCodeIsNull() {
            assertThatThrownBy(() -> service.createCouponWithConfiguration(
                    null, "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                    100, List.of()))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when amountOff optional wrapper is null")
        void shouldThrowNullPointerExceptionWhenAmountOffIsNull() {
            assertThatThrownBy(() -> service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    null, Optional.empty(), Optional.empty(), Optional.empty(),
                    100, List.of()))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when allowedCurrencies is null")
        void shouldThrowNullPointerExceptionWhenAllowedCurrenciesIsNull() {
            assertThatThrownBy(() -> service.createCouponWithConfiguration(
                    "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE,
                    Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                    100, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== updateCouponConfiguration ==========

    @Nested
    @DisplayName("updateCouponConfiguration")
    class UpdateCouponConfigurationTests {

        @Test
        @DisplayName("Should return updated coupon when all parameters are valid")
        void shouldReturnUpdatedCouponWhenAllParametersAreValid() {
            Date start = new Date(System.currentTimeMillis() - 86400000L);
            Date end   = new Date(System.currentTimeMillis() + 86400000L);

            // Coupons.withAmountOff(null) uses Optional.of(null) internally — pass non-null amountOff
            Coupons result = service.updateCouponConfiguration(
                    validSpecCoupon, gbpMoney, 30.0, start, end, List.of(DomainCurrency.GBP));

            assertThat(result.getPercentOff()).isPresent().contains(30.0);
        }

        @Test
        @DisplayName("Should throw PromoNotValidException when any currency in the list is not allowed")
        void shouldThrowPromoNotValidExceptionWhenCurrencyIsNotAllowed() {
            Date start = new Date(System.currentTimeMillis() - 86400000L);
            Date end   = new Date(System.currentTimeMillis() + 86400000L);

            assertThatThrownBy(() -> service.updateCouponConfiguration(
                    validSpecCoupon, gbpMoney, 20.0, start, end, List.of(DomainCurrency.CAD)))
                    .isInstanceOf(PromoNotValidException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw PromoNotValidException when updated configuration fails spec")
        void shouldThrowPromoNotValidExceptionWhenUpdatedConfigurationFailsSpec() {
            // Set end date in the past — spec will reject; amountOff must be non-null
            Date pastDate = new Date(System.currentTimeMillis() - 86400000L);
            Date olderDate = new Date(System.currentTimeMillis() - 172800000L);

            assertThatThrownBy(() -> service.updateCouponConfiguration(
                    validSpecCoupon, gbpMoney, 20.0, olderDate, pastDate, List.of()))
                    .isInstanceOf(PromoNotValidException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when originalCoupon is null")
        void shouldThrowNullPointerExceptionWhenOriginalCouponIsNull() {
            assertThatThrownBy(() -> service.updateCouponConfiguration(
                    null, null, 20.0, null, null, List.of()))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when allowedCurrencies is null")
        void shouldThrowNullPointerExceptionWhenAllowedCurrenciesIsNull() {
            assertThatThrownBy(() -> service.updateCouponConfiguration(
                    validSpecCoupon, null, 20.0, null, null, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== activateCoupon ==========

    @Nested
    @DisplayName("activateCoupon")
    class ActivateCouponTests {

        @Test
        @DisplayName("Should return activated coupon when coupon passes the spec")
        void shouldReturnActivatedCouponWhenCouponPassesSpec() {
            Coupons result = service.activateCoupon(validSpecCoupon);
            assertThat(result.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should be idempotent when coupon is already active")
        void shouldBeIdempotentWhenCouponIsAlreadyActive() {
            Coupons result = service.activateCoupon(activeValidCoupon);
            assertThat(result.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when coupon fails the spec")
        void shouldThrowIllegalArgumentExceptionWhenCouponFailsSpec() {
            // Expired coupon (end date in the past) fails the spec
            Coupons expiredCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withStartDate(new Date(System.currentTimeMillis() - 172800000L))
                    .withEndDate(new Date(System.currentTimeMillis() - 86400000L));
            expiredCoupon.pullUncommittedEvents();

            assertThatThrownBy(() -> service.activateCoupon(expiredCoupon))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.activateCoupon(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== deactivateCoupon ==========

    @Nested
    @DisplayName("deactivateCoupon")
    class DeactivateCouponTests {

        @Test
        @DisplayName("Should return deactivated coupon when coupon is active")
        void shouldReturnDeactivatedCouponWhenCouponIsActive() {
            Coupons result = service.deactivateCoupon(activeValidCoupon);
            assertThat(result.isActive()).isFalse();
        }

        @Test
        @DisplayName("Should be idempotent when coupon is already inactive")
        void shouldBeIdempotentWhenCouponIsAlreadyInactive() {
            // deactivateCoupon has no spec check — idempotent regardless of state
            Coupons result = service.deactivateCoupon(validSpecCoupon);
            assertThat(result.isActive()).isFalse();
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.deactivateCoupon(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== isCouponRedeemable ==========

    @Nested
    @DisplayName("isCouponRedeemable")
    class IsCouponRedeemableTests {

        @Test
        @DisplayName("Should return true when coupon is active and passes spec")
        void shouldReturnTrueWhenCouponIsActiveAndPassesSpec() {
            assertThat(service.isCouponRedeemable(activeValidCoupon)).isTrue();
        }

        @Test
        @DisplayName("Should return false when coupon is inactive regardless of spec")
        void shouldReturnFalseWhenCouponIsInactive() {
            assertThat(service.isCouponRedeemable(validSpecCoupon)).isFalse();
        }

        @Test
        @DisplayName("Should return false when coupon is active but end date is in the past")
        void shouldReturnFalseWhenCouponIsExpired() {
            Coupons expiredCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withStartDate(new Date(System.currentTimeMillis() - 172800000L))
                    .withEndDate(new Date(System.currentTimeMillis() - 86400000L))
                    .withActiveStatus(true);
            expiredCoupon.pullUncommittedEvents();

            assertThat(service.isCouponRedeemable(expiredCoupon)).isFalse();
        }

        @Test
        @DisplayName("Should return false when times_used equals max_users")
        void shouldReturnFalseWhenUsageIsExhausted() {
            Coupons exhaustedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 10)
                    .withTimesUsed(10) // times_used == max_users → spec fails
                    .withActiveStatus(true);
            exhaustedCoupon.pullUncommittedEvents();

            assertThat(service.isCouponRedeemable(exhaustedCoupon)).isFalse();
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.isCouponRedeemable(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== validateCouponApplicability ==========

    @Nested
    @DisplayName("validateCouponApplicability")
    class ValidateCouponApplicabilityTests {

        @Test
        @DisplayName("Should return false when coupon is not redeemable")
        void shouldReturnFalseWhenCouponIsNotRedeemable() {
            assertThat(service.validateCouponApplicability(validSpecCoupon)).isFalse();
        }

        @Test
        @DisplayName("Should return true when coupon is redeemable with no amountOff configured")
        void shouldReturnTrueWhenCouponIsRedeemableWithNoAmountOff() {
            // activeValidCoupon uses PERCENTAGE with no amountOff → currency check skipped
            assertThat(service.validateCouponApplicability(activeValidCoupon)).isTrue();
        }

        @Test
        @DisplayName("Should return true when coupon is redeemable with amountOff in an allowed currency")
        void shouldReturnTrueWhenCouponIsRedeemableWithAmountOffInAllowedCurrency() {
            Coupons couponWithAmount = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(gbpMoney)
                    .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                    .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                    .withTimesUsed(10)
                    .withActiveStatus(true);
            couponWithAmount.pullUncommittedEvents();

            assertThat(service.validateCouponApplicability(couponWithAmount)).isTrue();
        }

        @Test
        @DisplayName("Should return false when amountOff currency is not in the allowed spec")
        void shouldReturnFalseWhenAmountOffCurrencyIsNotAllowed() {
            // Build Money with a wider spec so we can construct it, then put it on a coupon
            CurrencyAllowedSpecification widerSpec = new CurrencyAllowedSpecification(
                    List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN, DomainCurrency.CAD));
            Money cadMoney = Money.of(DomainCurrency.CAD, 100L, widerSpec);

            Coupons couponWithCad = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(cadMoney)
                    .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                    .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                    .withTimesUsed(10)
                    .withActiveStatus(true);
            couponWithCad.pullUncommittedEvents();

            assertThat(service.validateCouponApplicability(couponWithCad)).isFalse();
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.validateCouponApplicability(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== calculateDiscount ==========

    @Nested
    @DisplayName("calculateDiscount")
    class CalculateDiscountTests {

        @Test
        @DisplayName("Should return price after percentage discount (baseAmount - percent% of baseAmount)")
        void shouldReturnPriceAfterPercentageDiscount() {
            // activeValidCoupon has percentOff=20; baseAmount=1000 GBP → 1000 - 200 = 800
            Coupons percentCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withPercentOff(20.0);
            percentCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(percentCoupon, gbpMoney);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("800"));
        }

        @Test
        @DisplayName("Should honour a fractional percentage discount without truncating it")
        void shouldHonourFractionalPercentageDiscount() {
            // percentOff=12.5; baseAmount=1000 GBP -> 1000 - 125 = 875
            Coupons fractionalPercentCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withPercentOff(12.5);
            fractionalPercentCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(fractionalPercentCoupon, gbpMoney);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("875"));
        }

        @Test
        @DisplayName("Should keep the decimal places of a percentage that does not divide evenly")
        void shouldKeepDecimalPlacesOfUnevenPercentage() {
            // percentOff=33.33; baseAmount=1000 GBP -> 1000 - 333.3 = 666.7
            Coupons unevenPercentCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withPercentOff(33.33);
            unevenPercentCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(unevenPercentCoupon, gbpMoney);

            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("666.7"));
        }

        @Test
        @DisplayName("Should return price after fixed amount discount in same currency")
        void shouldReturnPriceAfterFixedAmountDiscountInSameCurrency() {
            // amountOff=100 GBP; baseAmount=1000 GBP → 1000 - 100 = 900
            Money amountOff = Money.of(DomainCurrency.GBP, 100L, currencyAllowedSpec);
            Coupons fixedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(amountOff);
            fixedCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(fixedCoupon, gbpMoney);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("900"));
        }

        @Test
        @DisplayName("Should convert amountOff to baseAmount currency before subtracting")
        void shouldConvertAmountOffToBaseAmountCurrencyBeforeSubtracting() {
            // amountOff in USD; baseAmount in GBP → convertMoney called, then subtracted
            Money usdAmountOff = Money.of(DomainCurrency.USD, 100L, currencyAllowedSpec);
            Money convertedGbpAmount = Money.of(DomainCurrency.GBP, 79L, currencyAllowedSpec); // mock return

            when(currencyConversionService.convertMoney(usdAmountOff, DomainCurrency.GBP))
                    .thenReturn(convertedGbpAmount);

            Coupons fixedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(usdAmountOff);
            fixedCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(fixedCoupon, gbpMoney);

            verify(currencyConversionService).convertMoney(usdAmountOff, DomainCurrency.GBP);
            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            // 1000 - 79 = 921
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("921"));
        }

        @Test
        @DisplayName("Should return zero money when no discount is configured")
        void shouldReturnZeroMoneyWhenNoDiscountIsConfigured() {
            Coupons noDiscountCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            noDiscountCoupon.pullUncommittedEvents();

            Money result = service.calculateDiscount(noDiscountCoupon, gbpMoney);

            assertThat(result.getValue()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when baseAmount is zero")
        void shouldThrowIllegalArgumentExceptionWhenBaseAmountIsZero() {
            Money zeroMoney = Money.of(DomainCurrency.GBP, 0L, currencyAllowedSpec);
            Coupons coupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
                    .withPercentOff(20.0);
            coupon.pullUncommittedEvents();

            assertThatThrownBy(() -> service.calculateDiscount(coupon, zeroMoney))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("positive");
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.calculateDiscount(null, gbpMoney))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when baseAmount is null")
        void shouldThrowNullPointerExceptionWhenBaseAmountIsNull() {
            assertThatThrownBy(() -> service.calculateDiscount(activeValidCoupon, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== redeemCoupon ==========

    @Nested
    @DisplayName("redeemCoupon")
    class RedeemCouponTests {

        @Test
        @DisplayName("Should increment times_used by one when coupon is redeemable")
        void shouldIncrementTimesUsedByOneWhenCouponIsRedeemable() {
            int before = activeValidCoupon.getTimes_used();

            Coupons result = service.redeemCoupon(activeValidCoupon);

            assertThat(result.getTimes_used()).isEqualTo(before + 1);
        }

        @Test
        @DisplayName("Should throw IllegalStateException when coupon is not redeemable")
        void shouldThrowIllegalStateExceptionWhenCouponIsNotRedeemable() {
            // validSpecCoupon is inactive — validateCouponApplicability returns false
            assertThatThrownBy(() -> service.redeemCoupon(validSpecCoupon))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("redeemed");
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.redeemCoupon(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== forfeitCoupon ==========

    @Nested
    @DisplayName("forfeitCoupon")
    class ForfeitCouponTests {

        @Test
        @DisplayName("Should decrement times_used by one")
        void shouldDecrementTimesUsedByOne() {
            int before = activeValidCoupon.getTimes_used();

            Coupons result = service.forfeitCoupon(activeValidCoupon);

            assertThat(result.getTimes_used()).isEqualTo(before - 1);
        }

        @Test
        @DisplayName("Should decrement below zero when times_used is already zero")
        void shouldDecrementBelowZeroWhenTimesUsedIsAlreadyZero() {
            // Documents that forfeitCoupon has no lower-bound guard
            Coupons zeroCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            zeroCoupon.pullUncommittedEvents();

            Coupons result = service.forfeitCoupon(zeroCoupon);

            assertThat(result.getTimes_used()).isEqualTo(-1);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.forfeitCoupon(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== getRemainingUsageCount ==========

    @Nested
    @DisplayName("getRemainingUsageCount")
    class GetRemainingUsageCountTests {

        @Test
        @DisplayName("Should return max_users minus times_used for partial usage")
        void shouldReturnRemainingCountForPartialUsage() {
            // activeValidCoupon: max_users=100, times_used=10 → remaining=90
            assertThat(service.getRemainingUsageCount(activeValidCoupon)).isEqualTo(90);
        }

        @Test
        @DisplayName("Should return zero when times_used equals max_users")
        void shouldReturnZeroWhenUsageIsExhausted() {
            Coupons exhaustedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 10)
                    .withTimesUsed(10);
            exhaustedCoupon.pullUncommittedEvents();

            assertThat(service.getRemainingUsageCount(exhaustedCoupon)).isEqualTo(0);
        }

        @Test
        @DisplayName("Should return zero when times_used exceeds max_users")
        void shouldReturnZeroWhenTimesUsedExceedsMaxUsers() {
            Coupons overUsedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 10)
                    .withTimesUsed(15);
            overUsedCoupon.pullUncommittedEvents();

            assertThat(service.getRemainingUsageCount(overUsedCoupon)).isEqualTo(0);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.getRemainingUsageCount(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== getCouponUsagePercentage ==========

    @Nested
    @DisplayName("getCouponUsagePercentage")
    class GetCouponUsagePercentageTests {

        @Test
        @DisplayName("Should return correct percentage for partial usage")
        void shouldReturnCorrectPercentageForPartialUsage() {
            // activeValidCoupon: times_used=10, max_users=100 → 10.0%
            assertThat(service.getCouponUsagePercentage(activeValidCoupon)).isEqualTo(10.0);
        }

        @Test
        @DisplayName("Should return 100.0 when times_used equals max_users")
        void shouldReturnOneHundredWhenUsageIsExhausted() {
            Coupons fullCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 10)
                    .withTimesUsed(10);
            fullCoupon.pullUncommittedEvents();

            assertThat(service.getCouponUsagePercentage(fullCoupon)).isEqualTo(100.0);
        }

        @Test
        @DisplayName("Should return 0.0 when max_users is zero")
        void shouldReturnZeroWhenMaxUsersIsZero() {
            Coupons zeroMaxCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 0);
            zeroMaxCoupon.pullUncommittedEvents();

            assertThat(service.getCouponUsagePercentage(zeroMaxCoupon)).isEqualTo(0.0);
        }

        @Test
        @DisplayName("Should cap usage percentage at 100.0 when times_used exceeds max_users")
        void shouldCapUsagePercentageAtOneHundredWhenOverUsed() {
            Coupons overUsedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 10)
                    .withTimesUsed(50);
            overUsedCoupon.pullUncommittedEvents();

            assertThat(service.getCouponUsagePercentage(overUsedCoupon)).isEqualTo(100.0);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.getCouponUsagePercentage(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== calculateTotalDiscountProvided ==========

    @Nested
    @DisplayName("calculateTotalDiscountProvided")
    class CalculateTotalDiscountProvidedTests {

        @Test
        @DisplayName("Should return amountOff times times_used for a FIXED_AMOUNT coupon in GBP")
        void shouldReturnAmountOffTimesTimesUsedForFixedAmountGbpCoupon() {
            // amountOff=100 GBP, times_used=10 → total = 100 * 10 = 1000 GBP
            Money amountOff = Money.of(DomainCurrency.GBP, 100L, currencyAllowedSpec);
            Coupons fixedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(amountOff)
                    .withTimesUsed(10);
            fixedCoupon.pullUncommittedEvents();

            Money result = service.calculateTotalDiscountProvided(fixedCoupon);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("1000"));
        }

        @Test
        @DisplayName("Should convert amountOff to GBP before multiplying for non-GBP FIXED_AMOUNT coupon")
        void shouldConvertAmountOffToGbpBeforeMultiplyingForNonGbpCoupon() {
            // amountOff=100 USD; convertMoney returns 79 GBP; times_used=10 → 79 * 10 = 790
            Money usdAmountOff = Money.of(DomainCurrency.USD, 100L, currencyAllowedSpec);
            Money convertedGbp = Money.of(DomainCurrency.GBP, 79L, currencyAllowedSpec);
            when(currencyConversionService.convertMoney(usdAmountOff, DomainCurrency.GBP)).thenReturn(convertedGbp);

            Coupons fixedCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.FIXED_AMOUNT, 100)
                    .withAmountOff(usdAmountOff)
                    .withTimesUsed(10);
            fixedCoupon.pullUncommittedEvents();

            Money result = service.calculateTotalDiscountProvided(fixedCoupon);

            verify(currencyConversionService).convertMoney(usdAmountOff, DomainCurrency.GBP);
            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(new BigDecimal("790"));
        }

        @Test
        @DisplayName("Should return zero GBP for a PERCENTAGE coupon as transaction history is unavailable")
        void shouldReturnZeroForPercentageCouponAsTransactionHistoryIsUnavailable() {
            Money result = service.calculateTotalDiscountProvided(activeValidCoupon);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should return zero GBP when no discount is configured")
        void shouldReturnZeroWhenNoDiscountIsConfigured() {
            Coupons noDiscountCoupon = Coupons.createNew("SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100);
            noDiscountCoupon.pullUncommittedEvents();

            Money result = service.calculateTotalDiscountProvided(noDiscountCoupon);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should throw NullPointerException when coupon is null")
        void shouldThrowNullPointerExceptionWhenCouponIsNull() {
            assertThatThrownBy(() -> service.calculateTotalDiscountProvided(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
