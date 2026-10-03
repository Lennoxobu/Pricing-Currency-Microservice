package dev.golibe_fx.pricing_currency_microservice.application.stepdefinitions;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.And;
import org.junit.jupiter.api.Assertions;
import org.mockito.Mockito;
import reactor.core.publisher.Mono;

import java.util.*;

import static org.mockito.ArgumentMatchers.any;

/**
 * Step definitions for Price Rule Update Management feature tests.
 *
 * Implements Cucumber step definitions for UC2 (Update Price Rule),
 * UC3 & UC4 (Activate/Deactivate), and UC6 (Apply Cap) covering
 * update operations, status management, and cap modifications.
 */
public class price_rule_update_management_feature extends ApplicationTestData {

    // State management fields
    private PricingPolicyId currentPolicyId;
    private EventId currentEventId;
    private EditionId currentEditionId;
    private PricingPolicy existingPricingPolicy;
    private Coupons currentPromotion;
    private VotePrice currentVotePrice;

    private Mono<PricingPolicy> result;
    private Throwable error;
    private String errorMessage;


    // ========== UC2: Update Price Rule ==========

    private void mockTransparentSave() {
        Mockito.when(mockedPolicyRepo.save(any(PricingPolicy.class)))
               .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    }

    private Mono<PricingPolicy> effectiveResult() {
        return result != null ? result : sharedPolicyResult;
    }

    @Given("no price rule exists for event {string}")
    public void noPriceRuleExistsForEvent(String eventId) {
        currentEventId = new EventId(UUID.nameUUIDFromBytes(eventId.getBytes()));
        Mockito.when(mockedPolicyRepo.findByPolicyId(any())).thenReturn(Mono.empty());
    }

    @When("the admin updates the price rule price to {string}")
    public void theAdminUpdatesThePriceRulePriceTo(String priceStr) {
        try {
            Assertions.assertNotNull(effectiveResult(), "Existing policy should be present");
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();

            long priceMinor = (long) (Double.parseDouble(priceStr) * 100);
            DomainCurrency currency = current.getPrice().getPrice().getCurrency();
            Money updatedMoney = Money.of(currency, priceMinor, currencyAllowedSpecification);
            currentVotePrice = VotePrice.create(updatedMoney, current.getPrice().getMinQty(), current.getPrice().getStepQty());
            result = pricePolicyService.updateVotePriceAmount(current.getId(), updatedMoney);
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @And("the admin updates the price rule currency to {string}")
    public void theAdminUpdatesThePriceRuleCurrencyTo(String newCurrencyStr) {
        try {
            Assertions.assertNotNull(effectiveResult(), "Existing policy should be present");
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();

            DomainCurrency newCurrency = DomainCurrency.valueOf(newCurrencyStr);
            Money currentMoney = Money.of(newCurrency, current.getPrice().getPrice().getValue(), currencyAllowedSpecification);
            result = pricePolicyService.updateVotePriceAmount(current.getId(), currentMoney);
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @And("the admin updates the price rule with promotion {string}")
    public void theAdminUpdatesThePriceRuleWithPromotion(String promoCode) {
        try {
            Assertions.assertNotNull(effectiveResult(), "Existing policy should be present");
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();

            String digits = promoCode.replaceAll("[^0-9]", "");
            double percent = digits.isEmpty() ? 20.0 : Double.parseDouble(digits);
            currentPromotion = Coupons.createNew(promoCode, promoCode + " PROMO", CouponPromoType.PERCENTAGE, 100)
                    .withPercentOff(percent)
                    .withActiveStatus(true);
            currentPromotion.pullUncommittedEvents();

            Mockito.when(mockedCouponRepo.findCouponById(currentPromotion.getId())).thenReturn(Mono.just(currentPromotion));
            result = pricePolicyService.applyCoupon(current.getId(), currentPromotion.getId());
        } catch (Exception ex) {
            error = ex;
            errorMessage = ex.getMessage();
            sharedError = ex;
        }
    }

    @When("the admin updates the price rule for non-existent event")
    public void theAdminUpdatesThePriceRuleForNonExistentEvent() {
        try {
            result = pricePolicyService.updateVotePriceAmount(samplePolicyId, sampleValidMoney);
            result.block();
            Assertions.fail("Expected not-found error but update succeeded");
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @Then("the update should be successful")
    public void theUpdateShouldBeSuccessful() {
        Assertions.assertNull(error, "No error should have occurred: " + (error != null ? error.getMessage() : ""));
        PricingPolicy policy = effectiveResult().block();
        Assertions.assertNotNull(policy);
        if (currentPromotion != null) {
            Assertions.assertTrue(policy.getAppliedCoupon().isPresent(), "Coupon should be applied");
            Assertions.assertEquals(currentPromotion.getId(), policy.getAppliedCoupon().get());
        }
        if (currentVotePrice != null) {
            Assertions.assertEquals(currentVotePrice.getPrice().getCurrency(), policy.getPrice().getPrice().getCurrency());
        }
    }

    @Then("the update should fail")
    public void theUpdateShouldFail() {
        if (error != null) return;
        if (result != null) {
            try {
                result.block();
                Assertions.fail("Expected update to fail but it succeeded");
            } catch (Exception e) {
                error = e;
                errorMessage = e.getMessage();
                sharedError = e;
            }
        } else {
            Assertions.assertNotNull(error, "An error should have occurred");
        }
    }

    @Then("the update should succeed")
    public void theUpdateShouldSucceed() {
        Assertions.assertNull(error, "No error should have occurred");
        Assertions.assertNotNull(effectiveResult());
    }

    @And("the price rule should have a promotion applied")
    public void thePriceRuleShouldHaveAPromotionApplied() {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = effectiveResult().block();
        Assertions.assertNotNull(policy);
        Assertions.assertTrue(policy.getAppliedCoupon().isPresent(), "Coupon should be applied to the price rule");
    }

    @And("the price should be {string} {word}")
    public void thePriceShouldBe(String expectedPriceStr, String currency) {
        assertPolicyPrice(expectedPriceStr, currency);
    }

    @And("the currency should be {string}")
    public void theCurrencyShouldBe(String expectedCurrency) {
        Assertions.assertNull(error, "No error should have occurred");
        Assertions.assertNotNull(effectiveResult());
        Assertions.assertEquals(expectedCurrency, effectiveResult().block().getPrice().getPrice().getCurrency().name());
    }

    private void assertPolicyPrice(String expectedPriceStr, String currency) {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = effectiveResult().block();
        Assertions.assertNotNull(policy);
        long expectedMinor = (long) (Double.parseDouble(expectedPriceStr) * 100);
        Assertions.assertEquals(expectedMinor, policy.getPrice().getPrice().getValue().longValue(),
            "Expected price " + expectedPriceStr + " " + currency);
    }


    // ========== UC3 & UC4: Activate / Deactivate Price Rule ==========

    @Given("an event with ID {string} has an {word} price rule")
    public void anEventHasStatusPriceRule(String eventId, String statusWord) {
        PricingPolicy policy = samplePricingPolicy;

        if (statusWord.equalsIgnoreCase("inactive")) {
            policy = domainService.deactivatePricingPolicy(samplePricingPolicy);
            policy.pullUncommittedEvents();
        }

        existingPricingPolicy = policy;
        mockFindBy(policy.getId(), policy);
        mockTransparentSave();
        result = Mono.just(policy);
        sharedPolicyResult = result;
    }

    @When("the admin activates the rule")
    public void theAdminActivatesTheRule() {
        try {
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();
            result = pricePolicyService.activatePricingPolicy(current.getId());
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @When("the admin deactivates the rule")
    public void theAdminDeactivatesTheRule() {
        try {
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();
            result = pricePolicyService.deactivatePricingPolicy(current.getId());
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @When("admin attempts to activate again")
    public void adminAttemptsToActivateAgain() {
        theAdminActivatesTheRule();
    }

    @When("admin attempts to deactivate again")
    public void adminAttemptsToDeactivateAgain() {
        theAdminDeactivatesTheRule();
    }

    @Then("the price rule should be {word}")
    public void thePriceRuleShouldBe(String resultWord) {
        Assertions.assertNull(error, "No error should have occurred: " + (error != null ? error.getMessage() : ""));
        Assertions.assertNotNull(effectiveResult());
    }

    @And("the status should be {string}")
    public void theStatusShouldBe(String expectedStatus) {
        PricingPolicy policy = effectiveResult().block();
        Assertions.assertNotNull(policy);
        String normalised = expectedStatus.equals("INACTIVE") ? "DEACTIVATED" : expectedStatus;
        Assertions.assertEquals(normalised, policy.getStatus().name(),
            "Expected status " + expectedStatus + " but was " + policy.getStatus().name());
    }


    // ========== UC6: Apply Cap ==========

    @And("promotion with {int}% discount")
    public void promotionWithDiscount(int percent) {
        PricingPolicy current = effectiveResult().block();
        String couponCode = "PROMO" + percent + "DISC";
        currentPromotion = Coupons.createNew(couponCode, couponCode + " PROMO",
                        CouponPromoType.PERCENTAGE, 100)
                .withPercentOff((double) percent)
                .withActiveStatus(true);
        currentPromotion.pullUncommittedEvents();
        mockFindBy(current.getId(), current);
        Mockito.when(mockedCouponRepo.findCouponById(currentPromotion.getId()))
               .thenReturn(Mono.just(currentPromotion));
        mockTransparentSave();
        result = pricePolicyService.applyCoupon(current.getId(), currentPromotion.getId());
        sharedPolicyResult = result;
    }

    @When("the admin applies a cap of {int}")
    public void theAdminAppliesACap(int cap) {
        try {
            PricingPolicy current = effectiveResult().block();
            mockFindBy(current.getId(), current);
            mockTransparentSave();
            result = pricePolicyService.setVotePriceCap(current.getId(), cap);
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
            sharedError = e;
        }
    }

    @And("the vote cap should be {int}")
    public void theVoteCapShouldBe(int expectedCap) {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = effectiveResult().block();
        Assertions.assertNotNull(policy);
        Assertions.assertTrue(policy.getPrice().getCap().isPresent(), "Cap should be set");
        Assertions.assertEquals(expectedCap, (int) policy.getPrice().getCap().get(),
                "Expected vote cap " + expectedCap);
    }
}
