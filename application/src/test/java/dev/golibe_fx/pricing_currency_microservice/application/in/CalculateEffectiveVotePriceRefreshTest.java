package dev.golibe_fx.pricing_currency_microservice.application.in;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that calculateEffectiveVotePrice refreshes exchange rates on demand.
 *
 * This is the only application entry point that reaches a currency conversion, so it is
 * where the on-demand refresh hook lives. The refresh must run before the synchronous
 * domain discount calculation, and must not run when no conversion will happen.
 *
 * @see PricingPolicyManagementInputPortReactiveReactive
 * @see dev.golibe_fx.pricing_currency_microservice.application.out.ExchangeRateRefreshService
 */
@DisplayName("calculateEffectiveVotePrice rate refresh")
class CalculateEffectiveVotePriceRefreshTest extends ApplicationTestData {

    /** Coupon discounting a fixed amount in USD, forcing a conversion to the GBP base price. */
    private Coupons activeFixedAmountCouponInUsd() {
        return Coupons.createNew("SAVES1234", "SaveTen", CouponPromoType.FIXED_AMOUNT, 100)
                .withAmountOff(Money.of(DomainCurrency.USD, 100L, currencyAllowedSpecification))
                .withActiveStatus(true);
    }

    private PricingPolicy policyWithCoupon(Coupons coupon) {
        PricingPolicy policy = PricingPolicy.create(
                new PricingPolicyId(UUID.randomUUID()), sampleEditionId, sampleEventId, sampleVotePrice);
        policy.applyCoupon(coupon.getId());
        return policy;
    }

    private void givenPolicyAndCoupon(PricingPolicy policy, Coupons coupon) {
        Mockito.when(mockedPolicyRepo.findByPolicyId(policy.getId())).thenReturn(Mono.just(policy));
        Mockito.when(mockedCouponRepo.findCouponById(coupon.getId())).thenReturn(Mono.just(coupon));
    }

    /** Pushes the application clock past the staleness threshold so a refresh becomes due. */
    private void givenHeldRatesAreStale() {
        Mockito.when(timeProvider.now()).thenReturn(Instant.now().plus(Duration.ofHours(1)));
    }

    @Test
    @DisplayName("Should refresh rates before converting a coupon discount")
    void shouldRefreshRatesBeforeConvertingACouponDiscount() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        pricePolicyService.calculateEffectiveVotePrice(policy.getId()).block();

        Mockito.verify(mockedForexRateProvider).fetchAllRatesFor(DomainCurrency.USD);
    }

    @Test
    @DisplayName("Should apply the refreshed rate to the discount, not the previously held one")
    void shouldApplyTheRefreshedRateToTheDiscount() {
        // Seeded rate is USD→GBP 0.79; the provider now advertises 0.50
        Mockito.when(mockedForexRateProvider.fetchAllRatesFor(DomainCurrency.USD))
               .thenReturn(Flux.just(Currency.createNew(
                       DomainCurrency.USD, DomainCurrency.GBP, new BigDecimal("0.5000"))));

        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        Money effectivePrice = pricePolicyService.calculateEffectiveVotePrice(policy.getId()).block();

        // 100 USD off at the refreshed 0.50 rate is 50 GBP off the 1000 GBP base price
        assertEquals(0, effectivePrice.getValue().compareTo(new BigDecimal("950.0000")));
    }

    @Test
    @DisplayName("Should not refresh rates when the applied coupon is inactive")
    void shouldNotRefreshWhenTheCouponIsInactive() {
        Coupons coupon = activeFixedAmountCouponInUsd().withActiveStatus(false);
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        pricePolicyService.calculateEffectiveVotePrice(policy.getId()).block();

        Mockito.verify(mockedForexRateProvider, Mockito.never()).fetchAllRatesFor(Mockito.any());
    }

    @Test
    @DisplayName("Should not refresh rates when no coupon is applied")
    void shouldNotRefreshWhenNoCouponIsApplied() {
        PricingPolicy policy = PricingPolicy.create(
                new PricingPolicyId(UUID.randomUUID()), sampleEditionId, sampleEventId, sampleVotePrice);
        Mockito.when(mockedPolicyRepo.findByPolicyId(policy.getId())).thenReturn(Mono.just(policy));
        givenHeldRatesAreStale();

        Money effectivePrice = pricePolicyService.calculateEffectiveVotePrice(policy.getId()).block();

        assertEquals(0, effectivePrice.getValue().compareTo(sampleValidMoney.getValue()));
        Mockito.verify(mockedForexRateProvider, Mockito.never()).fetchAllRatesFor(Mockito.any());
    }
}
