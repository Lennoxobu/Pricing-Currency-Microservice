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
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that read paths return a policy carrying its effective price.
 *
 * The effective price is derived at read time rather than stored, so these assertions
 * cover both halves: that the discount reaches the caller, and that the policy's own
 * base price is left untouched so a later save cannot persist the discount.
 *
 * @see PricingPolicy#getEffectivePrice()
 * @see dev.golibe_fx.pricing_currency_microservice.application.out.ExchangeRateRefreshService
 */
@DisplayName("Effective vote price on read")
class EffectiveVotePriceOnReadTest extends ApplicationTestData {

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

    private void givenProviderQuotes(String usdToGbpRate) {
        Mockito.when(mockedForexRateProvider.fetchAllRatesFor(DomainCurrency.USD))
               .thenReturn(Flux.just(Currency.createNew(
                       DomainCurrency.USD, DomainCurrency.GBP, new BigDecimal(usdToGbpRate))));
    }

    // ========== Rate refresh on the read path ==========

    @Test
    @DisplayName("Should refresh rates before converting a coupon discount")
    void shouldRefreshRatesBeforeConvertingACouponDiscount() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        pricePolicyService.findPricingPolicyById(policy.getId()).block();

        Mockito.verify(mockedForexRateProvider).fetchAllRatesFor(DomainCurrency.USD);
    }

    @Test
    @DisplayName("Should apply the refreshed rate to the discount, not the previously held one")
    void shouldApplyTheRefreshedRateToTheDiscount() {
        givenProviderQuotes("0.5000"); // seeded rate is 0.79

        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        PricingPolicy found = pricePolicyService.findPricingPolicyById(policy.getId()).block();

        // 100 USD off at the refreshed 0.50 rate is 50 GBP off the 1000 GBP base price
        assertEquals(0, found.getEffectivePrice().getValue().compareTo(new BigDecimal("950.0000")));
    }

    @Test
    @DisplayName("Should not refresh rates when the applied coupon is inactive")
    void shouldNotRefreshWhenTheCouponIsInactive() {
        Coupons coupon = activeFixedAmountCouponInUsd().withActiveStatus(false);
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);
        givenHeldRatesAreStale();

        pricePolicyService.findPricingPolicyById(policy.getId()).block();

        Mockito.verify(mockedForexRateProvider, Mockito.never()).fetchAllRatesFor(Mockito.any());
    }

    @Test
    @DisplayName("Should not refresh rates when no coupon is applied")
    void shouldNotRefreshWhenNoCouponIsApplied() {
        PricingPolicy policy = PricingPolicy.create(
                new PricingPolicyId(UUID.randomUUID()), sampleEditionId, sampleEventId, sampleVotePrice);
        Mockito.when(mockedPolicyRepo.findByPolicyId(policy.getId())).thenReturn(Mono.just(policy));
        givenHeldRatesAreStale();

        PricingPolicy found = pricePolicyService.findPricingPolicyById(policy.getId()).block();

        assertEquals(0, found.getEffectivePrice().getValue().compareTo(sampleValidMoney.getValue()));
        Mockito.verify(mockedForexRateProvider, Mockito.never()).fetchAllRatesFor(Mockito.any());
    }

    // ========== Base price is never disturbed ==========

    @Test
    @DisplayName("Should discount the effective price while leaving the stored base price intact")
    void shouldDiscountEffectivePriceWhileLeavingBasePriceIntact() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);

        PricingPolicy found = pricePolicyService.findPricingPolicyById(policy.getId()).block();

        // 100 USD off at the seeded 0.79 rate is 79 GBP off the 1000 GBP base
        assertEquals(0, found.getEffectivePrice().getValue().compareTo(new BigDecimal("921.0000")));
        // The base price must survive, or a subsequent save would persist the discount
        assertEquals(0, found.getPrice().getPrice().getValue().compareTo(new BigDecimal("1000")));
    }

    @Test
    @DisplayName("Should return the same effective price when the same policy is read twice")
    void shouldReturnSameEffectivePriceWhenPolicyIsReadTwice() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        PricingPolicy policy = policyWithCoupon(coupon);
        givenPolicyAndCoupon(policy, coupon);

        PricingPolicy first = pricePolicyService.findPricingPolicyById(policy.getId()).block();
        PricingPolicy second = pricePolicyService.findPricingPolicyById(policy.getId()).block();

        // Each read derives from the base price, so repeated reads cannot compound
        assertEquals(0, first.getEffectivePrice().getValue().compareTo(second.getEffectivePrice().getValue()));
    }

    // ========== Collection reads ==========

    @Test
    @DisplayName("Should look a shared coupon up once across a stream of policies")
    void shouldLookSharedCouponUpOnceAcrossStreamOfPolicies() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        List<PricingPolicy> policies = List.of(
                policyWithCoupon(coupon), policyWithCoupon(coupon), policyWithCoupon(coupon));

        Mockito.when(mockedPolicyRepo.findByStatus(PricingPolicy.Status.ACTIVE))
               .thenReturn(Flux.fromIterable(policies));
        Mockito.when(mockedCouponRepo.findCouponById(coupon.getId())).thenReturn(Mono.just(coupon));

        List<PricingPolicy> found = pricePolicyService.findActivePricingPolicies().collectList().block();

        assertEquals(3, found.size());
        // All three share one coupon, so one lookup should serve the whole stream
        Mockito.verify(mockedCouponRepo, Mockito.times(1)).findCouponById(coupon.getId());
        found.forEach(policy ->
                assertEquals(0, policy.getEffectivePrice().getValue().compareTo(new BigDecimal("921.0000"))));
    }

    @Test
    @DisplayName("Should reuse the coupon already fetched when searching by coupon code")
    void shouldReuseCouponAlreadyFetchedWhenSearchingByCouponCode() {
        Coupons coupon = activeFixedAmountCouponInUsd();
        List<PricingPolicy> policies = List.of(policyWithCoupon(coupon), policyWithCoupon(coupon));

        Mockito.when(mockedCouponRepo.findCouponByCode("SAVES1234")).thenReturn(Mono.just(coupon));
        Mockito.when(mockedPolicyRepo.findAllByCoupon(coupon.getId())).thenReturn(Flux.fromIterable(policies));

        List<PricingPolicy> found =
                pricePolicyService.findPricingPoliciesByCouponCode("SAVES1234").collectList().block();

        assertEquals(2, found.size());
        // The coupon arrives from findCouponByCode, so no per-policy lookup should occur
        Mockito.verify(mockedCouponRepo, Mockito.never()).findCouponById(Mockito.any());
        found.forEach(policy ->
                assertEquals(0, policy.getEffectivePrice().getValue().compareTo(new BigDecimal("921.0000"))));
    }
}
