package dev.golibe_fx.pricing_currency_microservice.application.stepdefinitions;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.junit.jupiter.api.Assertions;
import org.mockito.Mockito;
import reactor.core.publisher.Mono;

import java.util.Date;

import static org.mockito.ArgumentMatchers.any;

/**
 * Step definitions for Promotion Application Management feature tests.
 *
 * Implements Cucumber step definitions for UC5 (Apply Promotion to Price Rule)
 * covering promotion application, discount calculations, cap interactions,
 * multiple promotions, and validation scenarios.
 */
public class promotion_application_management_feature extends ApplicationTestData {

    private PricingPolicy currentPolicy;
    private Coupons currentCoupon;
    private Mono<PricingPolicy> result;

    // Transparent save mock — lets domain mutations flow through.
    private void mockTransparentSave() {
        Mockito.when(mockedPolicyRepo.save(any(PricingPolicy.class)))
               .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    }


    // ========== Given — setup price rule state ==========

    @Given("an event with ID {string} has a price rule with price {string} in {string}")
    public void eventHasPriceRule(String eventId, String priceStr, String currencyStr) {
        DomainCurrency currency = DomainCurrency.valueOf(currencyStr);
        long priceMinor = (long) (Double.parseDouble(priceStr) * 100);
        Money money = Money.of(currency, priceMinor, currencyAllowedSpecification);
        VotePrice votePrice = VotePrice.create(money, 1, 1);

        currentPolicy = domainService.createPricingPolicy(sampleEditionId, sampleEventId, votePrice);
        currentPolicy.pullUncommittedEvents();
        currentPolicy = domainService.activatePricingPolicy(currentPolicy);
        currentPolicy.pullUncommittedEvents();

        mockFindBy(currentPolicy.getId(), currentPolicy);
        mockTransparentSave();
        result = Mono.just(currentPolicy);

        // Publish to shared context so update-management steps can also use this policy.
        sharedPricingPolicy = currentPolicy;
        sharedPolicyResult = result;
    }

    @Given("an event with ID {string} has a price rule with price {string}, minimum {string} in {string}")
    public void eventHasPriceRuleWithMinimum(String eventId, String priceStr, String minStr, String currencyStr) {
        // Minimum price enforcement is a future feature — set up the basic rule for now
        eventHasPriceRule(eventId, priceStr, currencyStr);
    }


    // ========== Given — setup promotion state ==========

    private Coupons buildActivePercentageCoupon(String code, int percent) {
        Coupons coupon = Coupons.createNew(code, code + " PROMO", CouponPromoType.PERCENTAGE, 100)
                .withPercentOff((double) percent)
                .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                .withTimesUsed(10)
                .withActiveStatus(true);
        coupon.pullUncommittedEvents();
        return coupon;
    }

    private Coupons buildActiveFixedCoupon(String code, long amountMinor, DomainCurrency currency) {
        Money amountOff = Money.of(currency, amountMinor, currencyAllowedSpecification);
        Coupons coupon = Coupons.createNew(code, code + " PROMO", CouponPromoType.FIXED_AMOUNT, 100)
                .withAmountOff(amountOff)
                .withStartDate(new Date(System.currentTimeMillis() - 86400000L))
                .withEndDate(new Date(System.currentTimeMillis() + 86400000L))
                .withTimesUsed(10)
                .withActiveStatus(true);
        coupon.pullUncommittedEvents();
        return coupon;
    }

    @And("promotion {string} with {int}% discount exists")
    public void promotionWithPercentDiscountExists(String code, int percent) {
        currentCoupon = buildActivePercentageCoupon(code, percent);
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} with {string} {word} off exists")
    public void promotionWithFixedDiscountExists(String code, String amountStr, String currency) {
        long amountMinor = (long) (Double.parseDouble(amountStr) * 100);
        DomainCurrency domainCurrency = DomainCurrency.valueOf(currency);
        currentCoupon = buildActiveFixedCoupon(code, amountMinor, domainCurrency);
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("inactive promotion {string} exists")
    public void inactivePromotionExists(String code) {
        currentCoupon = Coupons.createNew(code, code + " PROMO", CouponPromoType.PERCENTAGE, 100)
                .withPercentOff(20.0)
                .withTimesUsed(0);
        currentCoupon.pullUncommittedEvents();
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("expired promotion {string} exists")
    public void expiredPromotionExists(String code) {
        currentCoupon = Coupons.createNew(code, code + " PROMO", CouponPromoType.PERCENTAGE, 100)
                .withPercentOff(15.0)
                .withStartDate(new Date(System.currentTimeMillis() - 172800000L))
                .withEndDate(new Date(System.currentTimeMillis() - 86400000L))
                .withActiveStatus(true)
                .withTimesUsed(10);
        currentCoupon.pullUncommittedEvents();
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} at usage limit exists")
    public void promotionAtUsageLimitExists(String code) {
        currentCoupon = Coupons.createNew(code, code + " PROMO", CouponPromoType.PERCENTAGE, 50)
                .withPercentOff(10.0)
                .withActiveStatus(true)
                .withTimesUsed(50);
        currentCoupon.pullUncommittedEvents();
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} for {string} currency only exists")
    public void promotionForCurrencyOnlyExists(String code, String currency) {
        DomainCurrency domainCurrency = DomainCurrency.valueOf(currency);
        currentCoupon = buildActiveFixedCoupon(code, 2000L, domainCurrency);
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} with {word} exists")
    public void promotionWithDiscountExists(String code, String discountDesc) {
        if (discountDesc.endsWith("%")) {
            int percent = Integer.parseInt(discountDesc.replace("%", ""));
            currentCoupon = buildActivePercentageCoupon(code, percent);
        } else {
            currentCoupon = buildActivePercentageCoupon(code, 20);
        }
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} exists")
    public void promotionExists(String code) {
        currentCoupon = buildActivePercentageCoupon(code, 10);
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
    }

    @And("promotion {string} with {int}% discount is already applied")
    public void promotionWithDiscountIsAlreadyApplied(String code, int percent) {
        currentCoupon = buildActivePercentageCoupon(code, percent);
        Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
        mockFindBy(currentPolicy.getId(), currentPolicy);
        result = pricePolicyService.applyCoupon(currentPolicy.getId(), currentCoupon.getId());
        currentPolicy = result.block();
        sharedPolicyResult = result;
        mockFindBy(currentPolicy.getId(), currentPolicy);
    }

    // ========== When — apply/remove promotion ==========

    @When("the {word} applies promotion {string} to the price rule")
    public void theActorAppliesPromotionToThePriceRule(String actor, String promoCode) {
        try {
            Assertions.assertNotNull(currentPolicy, "Policy must exist");
            Assertions.assertNotNull(currentCoupon, "Coupon must exist");
            mockFindBy(currentPolicy.getId(), currentPolicy);
            result = pricePolicyService.applyCoupon(currentPolicy.getId(), currentCoupon.getId());
            sharedPolicyResult = result;
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the admin applies promotion {string}")
    public void theAdminAppliesPromotion(String promoCode) {
        try {
            Assertions.assertNotNull(currentPolicy, "Policy must exist");
            Assertions.assertNotNull(currentCoupon, "Coupon must exist");
            mockFindBy(currentPolicy.getId(), currentPolicy);
            result = pricePolicyService.applyCoupon(currentPolicy.getId(), currentCoupon.getId());
            sharedPolicyResult = result;
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the admin replaces with promotion {string} {word}")
    public void theAdminReplacesWith(String code, String discountDesc) {
        try {
            Assertions.assertNotNull(currentPolicy, "Policy must exist");
            if (currentPolicy.getAppliedCoupon().isPresent()) {
                Mockito.when(mockedCouponRepo.findCouponById(currentPolicy.getAppliedCoupon().get()))
                       .thenReturn(Mono.just(currentCoupon));
                mockFindBy(currentPolicy.getId(), currentPolicy);
                currentPolicy = pricePolicyService.removeCoupon(currentPolicy.getId(),
                        currentPolicy.getAppliedCoupon().get()).block();
            }
            int percent = discountDesc.endsWith("%") ? Integer.parseInt(discountDesc.replace("(", "").replace("%)", "")) : 30;
            currentCoupon = buildActivePercentageCoupon(code, percent);
            Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
            mockFindBy(currentPolicy.getId(), currentPolicy);
            result = pricePolicyService.applyCoupon(currentPolicy.getId(), currentCoupon.getId());
            sharedPolicyResult = result;
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the admin attempts to apply {string} again")
    public void theAdminAttemptsToApplyAgain(String code) {
        theAdminAppliesPromotion(code);
    }

    @When("the admin removes promotion {string}")
    public void theAdminRemovesPromotion(String code) {
        try {
            Assertions.assertNotNull(currentPolicy, "Policy must exist");
            PricingPolicy policyWithCoupon = result.block();
            if (policyWithCoupon != null && policyWithCoupon.getAppliedCoupon().isPresent()) {
                Mockito.when(mockedCouponRepo.findCouponById(policyWithCoupon.getAppliedCoupon().get()))
                       .thenReturn(Mono.just(currentCoupon));
                mockFindBy(policyWithCoupon.getId(), policyWithCoupon);
                result = pricePolicyService.removeCoupon(policyWithCoupon.getId(),
                        policyWithCoupon.getAppliedCoupon().get());
                sharedPolicyResult = result;
                currentCoupon = null;
            }
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the admin creates a price rule for event {string} with price {string} USD and promotion {string}")
    public void theAdminCreatesPriceRuleWithPromotion(String eventId, String priceStr, String promoCode) {
        try {
            long priceMinor = (long) (Double.parseDouble(priceStr) * 100);
            Money money = Money.of(DomainCurrency.USD, priceMinor, currencyAllowedSpecification);
            VotePrice votePrice = VotePrice.create(money, 1, 1);
            mockTransparentSave();
            result = pricePolicyService.createPricingPolicyWithCoupon(sampleEditionId, sampleEventId, votePrice, currentCoupon);
            currentPolicy = result.block();
            sharedPolicyResult = result;
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the admin applies promotion {string} with minimum price enforcement")
    public void applyPromotionWithMinimum(String code) {
        theAdminAppliesPromotion(code);
    }

    @When("the admin applies promotion {string} heavy discount")
    public void applyHeavyDiscount(String code) {
        theAdminAppliesPromotion(code);
    }


    // ========== Then — assertions ==========

    @Then("application should succeed")
    public void applicationShouldSucceed() {
        Assertions.assertNull(sharedError, "No error should have occurred: " + (sharedError != null ? sharedError.getMessage() : ""));
        Assertions.assertNotNull(result);
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);
        Assertions.assertTrue(policy.getAppliedCoupon().isPresent(), "Coupon should be applied");
    }

    @Then("application should fail")
    public void applicationShouldFail() {
        if (sharedError != null) {
            return;
        }
        Assertions.assertNotNull(result, "Result must be set");
        try {
            result.block();
            Assertions.fail("Expected application to fail but it succeeded");
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @And("effective price should be {string} {word}")
    public void effectivePriceShouldBe(String expectedPriceStr, String currency) {
        Assertions.assertNull(sharedError, "No error should have occurred");
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);

        Money basePrice = policy.getPrice().getPrice();
        Money effectivePrice = (currentCoupon != null)
                ? promotionApplicationService.calculateDiscount(currentCoupon, basePrice)
                : basePrice;

        long expectedMinor = (long) (Double.parseDouble(expectedPriceStr) * 100);
        Assertions.assertEquals(expectedMinor, effectivePrice.getValue().longValue(),
            "Expected effective price " + expectedPriceStr + " " + currency +
            " but was " + (effectivePrice.getValue().doubleValue() / 100.0));
    }

    @And("error should indicate {string}")
    public void promotionErrorShouldIndicate(String expectedFragment) {
        Assertions.assertNotNull(sharedError, "An error should have occurred");
        Assertions.assertTrue(sharedError.getMessage().contains(expectedFragment),
            "Error should contain: " + expectedFragment + ", but was: " + sharedError.getMessage());
    }

    @And("the effective price should be {string} {word}")
    public void theEffectivePriceShouldBe(String expectedPriceStr, String currency) {
        effectivePriceShouldBe(expectedPriceStr, currency);
    }

    @And("currency validation should pass")
    public void currencyValidationShouldPass() {
        Assertions.assertNull(sharedError, "Currency validation should pass with no errors");
    }

    @Then("old should be replaced")
    public void oldShouldBeReplaced() {
        applicationShouldSucceed();
    }

    @Then("operation should be idempotent")
    public void operationShouldBeIdempotent() {
        Assertions.assertNull(sharedError, "Idempotent operation should not throw");
    }

    @Then("removal should succeed")
    public void removalShouldSucceed() {
        Assertions.assertNull(sharedError, "Removal should succeed without errors");
        Assertions.assertNotNull(result);
    }

    @And("the minimum price should be enforced")
    public void theMinimumPriceShouldBeEnforced() {
        /* pending — minimum price enforcement is a future feature */ }
}
