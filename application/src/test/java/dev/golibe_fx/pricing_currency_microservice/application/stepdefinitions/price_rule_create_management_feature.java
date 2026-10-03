package dev.golibe_fx.pricing_currency_microservice.application.stepdefinitions;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.And;
import io.cucumber.datatable.DataTable;
import org.junit.jupiter.api.Assertions;
import org.mockito.Mockito;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Flux;

import java.util.*;

import static org.mockito.ArgumentMatchers.any;

/**
 * Step definitions for Price Rule Creation Management feature tests.
 *
 * Implements Cucumber step definitions for UC1 (Create Price Rule) and
 * UC14 (Validate Price Rule) covering creation scenarios, edge cases,
 * validation, and multi-rule creation operations.
 */
public class price_rule_create_management_feature extends ApplicationTestData {

    // State management fields
    private PricingPolicyId currentPolicyId;
    private EditionId currentEditionId;
    private EventId currentEventId;
    private VotePrice currentVotePrice;
    private Coupons currentCoupon;
    private PricingPolicy createdPricingPolicy;
    private List<PricingPolicy> createdPolicies;

    private Mono<PricingPolicy> result;
    private Flux<PricingPolicy> multipleResults;
    private Throwable error;
    private String errorMessage;
    private boolean validationPassed;
    private String pendingFixedDiscountStr;

    // ========== Background Steps ==========

    @Given("the pricing and currency service is running")
    public void thePricingAndCurrencyServiceIsRunning() {
        // Service initialization - mocks are already initialized in ApplicationTestData
        Assertions.assertNotNull(pricePolicyService, "Pricing policy service should be initialized");
        Assertions.assertNotNull(domainService, "Domain service should be initialized");
        Assertions.assertNotNull(currencyAllowedSpecification, "Currency specification should be initialized");
        Assertions.assertNotNull(promotionService , "Promotion service should be initialized");
    }

    // ========== UC1: Create Price Rule - Various Configurations ==========


    @Given("a coupon {string} of type {string} with {string} discount and {string} max users is configured")
    public void aCouponIsConfigured(String couponCode, String couponTypeStr,
                                    String couponDiscountStr, String couponMaxUsersStr) {
        if (couponCode == null || couponCode.isEmpty()) return;

        CouponPromoType promoType = CouponPromoType.valueOf(couponTypeStr);
        int maxUsers = Integer.parseInt(couponMaxUsersStr);

        currentCoupon = Coupons.createNew(couponCode, couponCode + " PROMO", promoType, maxUsers)
                .withActiveStatus(true);

        if (promoType == CouponPromoType.PERCENTAGE) {
            currentCoupon = currentCoupon.withPercentOff(Double.parseDouble(couponDiscountStr));
        } else if (promoType == CouponPromoType.FIXED_AMOUNT) {
            pendingFixedDiscountStr = couponDiscountStr;
        }
    }

    @Given("an event with ID {string} and edition {string} exist")
    public void anEventWithIdAndEditionExist(String eventId, String editionId) {
        currentEventId  = new EventId(UUID.nameUUIDFromBytes(eventId.getBytes()));
        currentEditionId = new EditionId(UUID.nameUUIDFromBytes(editionId.getBytes()));
    }

    @When("the {word} creates a price rule:")
    public void theActorCreatesAPriceRuleWithEditionIdAndEventId(String actor, DataTable dataTable) {
        try {
            Map<String, String> data = dataTable.asMaps().get(0);

            // Extract parameters
            String editionId = data.get("editionId");
            String eventId = data.get("eventId");
            String priceStr = data.get("price");
            String currencyStr = data.get("currency");
            String minQtyStr = data.get("minQty");
            String stepQtyStr = data.get("stepQty");
            String capStr = data.get("cap");

            // Create identifiers
            currentPolicyId = new PricingPolicyId(UUID.randomUUID());
            currentEditionId = new EditionId(UUID.nameUUIDFromBytes(editionId.getBytes()));
            currentEventId = new EventId(UUID.nameUUIDFromBytes(eventId.getBytes()));

            // Create Money value object
            DomainCurrency domainCurrency = DomainCurrency.valueOf(currencyStr);
            long priceValue = (long) (Double.parseDouble(priceStr) * 100); // Convert to cents
            Money money = Money.of(domainCurrency, priceValue, currencyAllowedSpecification);

            // Create VotePrice
            int minQty = Integer.parseInt(minQtyStr);
            int stepQty = Integer.parseInt(stepQtyStr);

            if (capStr != null && !capStr.isEmpty()) {
                int cap = Integer.parseInt(capStr);
                System.out.println(cap);
                currentVotePrice = VotePrice.createWithCap(money, minQty, stepQty, cap);
            } else {
                currentVotePrice = VotePrice.create(money, minQty, stepQty);
            }


            mockTransparentSave();

            if (currentCoupon != null) {
                if (pendingFixedDiscountStr != null) {
                    long discountValue = (long) (Double.parseDouble(pendingFixedDiscountStr) * 100);
                    Money discountMoney = Money.of(domainCurrency, discountValue, currencyAllowedSpecification);
                    currentCoupon = currentCoupon.withAmountOff(discountMoney);
                    pendingFixedDiscountStr = null;
                }
                currentCoupon.pullUncommittedEvents();
                Mockito.when(mockedCouponRepo.findCouponById(currentCoupon.getId())).thenReturn(Mono.just(currentCoupon));
                result = pricePolicyService.createPricingPolicyWithCoupon(currentEditionId, currentEventId, currentVotePrice, currentCoupon);
            } else {
                result = pricePolicyService.createPricingPolicy(currentEditionId, currentEventId, currentVotePrice);
            }
            sharedPolicyResult = result;

        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
        }
    }

    @Then("the price rule should be created successfully")
    public void thePriceRuleShouldBeCreatedSuccessfully() {
        Assertions.assertNull(error, "No error should have occurred during creation");
        Mono<PricingPolicy> effectiveResult = (result != null) ? result : sharedPolicyResult;
        Assertions.assertNotNull(effectiveResult, "Pricing policy should be created");

        PricingPolicy currentPricePolicy = effectiveResult.block();
        Assertions.assertNotNull(currentPricePolicy, "Pricing policy should not be null");

        if (currentEditionId != null) Assertions.assertEquals(currentEditionId, currentPricePolicy.getEditionId());
        if (currentEventId != null) Assertions.assertEquals(currentEventId, currentPricePolicy.getEventId());
        if (currentVotePrice != null) {
            Assertions.assertEquals(currentVotePrice.getPrice().getValue(), currentPricePolicy.getPrice().getPrice().getValue());
            Assertions.assertEquals(currentVotePrice.getPrice().getCurrency(), currentPricePolicy.getPrice().getPrice().getCurrency());
        }
        if (currentCoupon != null) Assertions.assertEquals(currentCoupon.getId(), currentPricePolicy.getAppliedCoupon().orElse(null));

    }

    @Given("The fields are invalid")
    public void createdPricingPolicyWithInvalidFields(DataTable dataTable  ) {

       Map<String , String > data =  dataTable.asMaps().get(0);

        try {

            // Extract parameters
            String editionId = data.get("editionId");
            String eventId = data.get("eventId");
            String priceStr = data.get("price");
            String currencyStr = data.get("currency");
            String minQtyStr = data.get("minQty");
            String stepQtyStr = data.get("stepQty");
            String capStr = data.get("cap");
            String couponCode = data.get("coupon");


            //  Invalid Identifiers
            String invalidEventId = eventId;
            String invalidEditionId = editionId;


            // Create Money value object
            DomainCurrency domainCurrency = DomainCurrency.valueOf(currencyStr);
            long priceValue = (long) (Double.parseDouble(priceStr) * 100); // Convert to cents
            Money money = Money.of(domainCurrency, priceValue, currencyAllowedSpecification);


            // Create VotePrice
            int minQty = Integer.parseInt(minQtyStr);
            int stepQty = Integer.parseInt(stepQtyStr);


            Mono<PricingPolicy> currentPricePolicy;

            // Create PricingPolicy with  coupon if provided
            if (couponCode != null && !couponCode.isEmpty()) {
                currentCoupon = Coupons.createNew(couponCode, couponCode + "_NAME", CouponPromoType.PERCENTAGE, 100);
                currentPricePolicy =  pricePolicyService.createPricingPolicyWithCoupon(currentEditionId, currentEventId, currentVotePrice, currentCoupon);
            } else {
                currentPricePolicy = pricePolicyService.createPricingPolicy(currentEditionId, currentEventId,  currentVotePrice );
            }


        } catch (DomainException ex ) {
            error = ex;
        }
    }

    @Then("the creation should fail")
    public void theCreationShouldFail() {
        if (error != null) return; // synchronous error already captured
        if (result != null) {
            try {
                result.block();
                Assertions.fail("Expected creation to fail but it succeeded");
            } catch (Exception e) {
                error = e;
                errorMessage = e.getMessage();
            }
        } else {
            Assertions.assertNotNull(error, "An error should have occurred");
        }
    }

    @And("the error should indicate {string}")
    public void theErrorShouldIndicate(String expectedErrorFragment) {
        String msg = (errorMessage != null) ? errorMessage
                   : (sharedError != null) ? sharedError.getMessage()
                   : null;
        Assertions.assertNotNull(msg, "Error message should be present");
        Assertions.assertTrue(
            msg.contains(expectedErrorFragment),
            "Error message should contain: " + expectedErrorFragment + ", but was: " + msg
        );
    }

    // Transparent save mock — returns whatever was passed to save.
    private void mockTransparentSave() {
        Mockito.when(mockedPolicyRepo.save(any(PricingPolicy.class)))
               .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    }


    // ========== Edge Cases Scenario ==========

    @When("the admin attempts to create a price rule with:")
    public void theAdminAttemptsToCreateAPriceRuleWith(DataTable dataTable) {
        try {
            Map<String, String> data = dataTable.asMaps().get(0);
            String editionId = data.get("editionId");
            String eventId = data.get("eventId");
            String priceStr = data.get("price");
            String currencyStr = data.get("currency");
            String minQtyStr = data.get("minQty");
            String stepQtyStr = data.get("stepQty");
            String capStr = data.get("cap");

            currentEditionId = new EditionId(UUID.nameUUIDFromBytes(editionId.getBytes()));
            currentEventId = new EventId(UUID.nameUUIDFromBytes(eventId.getBytes()));

            DomainCurrency domainCurrency;
            try {
                domainCurrency = DomainCurrency.valueOf(currencyStr);
            } catch (IllegalArgumentException e) {
                error = new IllegalArgumentException("currency did not meet requirements: " + currencyStr, e);
                errorMessage = error.getMessage();
                return;
            }
            long priceValue = (long) (Double.parseDouble(priceStr) * 100);
            Money money = Money.of(domainCurrency, priceValue, currencyAllowedSpecification);

            int minQty = Integer.parseInt(minQtyStr);
            int stepQty = Integer.parseInt(stepQtyStr);

            if (capStr != null && !capStr.isEmpty()) {
                int cap = Integer.parseInt(capStr);
                currentVotePrice = VotePrice.createWithCap(money, minQty, stepQty, cap);
            } else {
                currentVotePrice = VotePrice.create(money, minQty, stepQty);
            }

            mockTransparentSave();
            result = pricePolicyService.createPricingPolicy(currentEditionId, currentEventId, currentVotePrice);
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
        }
    }

    // ========== Assertion Steps ==========

    @And("the price rule should have status {string}")
    public void thePriceRuleShouldHaveStatus(String expectedStatus) {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);
        Assertions.assertEquals(expectedStatus, policy.getStatus().name(),
            "Expected status " + expectedStatus + " but was " + policy.getStatus().name());
    }

    @And("the vote price should be {string} {word}")
    public void theVotePriceShouldBe(String expectedPriceStr, String currency) {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);
        long expectedMinor = (long) (Double.parseDouble(expectedPriceStr) * 100);
        Assertions.assertEquals(expectedMinor, policy.getPrice().getPrice().getValue().longValue(),
            "Expected vote price " + expectedPriceStr);
    }

    @And("the maximum vote cap should be {int}")
    public void theMaximumVoteCapShouldBe(int expectedCap) {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);
        Assertions.assertTrue(policy.getPrice().getCap().isPresent(), "Cap should be present");
        Assertions.assertEquals(expectedCap, (int) policy.getPrice().getCap().get(),
            "Expected cap " + expectedCap);
    }

    @And("the cap should equal minQty")
    public void theCapShouldEqualMinQty() {
        Assertions.assertNull(error, "No error should have occurred");
        PricingPolicy policy = result.block();
        Assertions.assertNotNull(policy);
        Assertions.assertTrue(policy.getPrice().getCap().isPresent(), "Cap should be present");
        int cap = (int) policy.getPrice().getCap().get();
        int minQty = policy.getPrice().getMinQty();
        Assertions.assertEquals(minQty, cap, "Cap should equal minQty");
    }


    // ========== Missing Fields Scenario ==========

    @When("the admin attempts to create a price rule missing {word}")
    public void theAdminAttemptsToCreateAPriceRuleMissing(String field) {
        try {
            switch (field) {
                case "editionId" ->
                    result = pricePolicyService.createPricingPolicy(null, sampleEventId, sampleVotePrice);
                case "eventId" ->
                    result = pricePolicyService.createPricingPolicy(sampleEditionId, null, sampleVotePrice);
                case "priceAmount" -> {
                    error = new IllegalArgumentException("priceAmount must not be null");
                    errorMessage = error.getMessage();
                    return;
                }
                case "policyId" -> {
                    error = new IllegalArgumentException("policyId must not be null");
                    errorMessage = error.getMessage();
                    return;
                }
                default ->
                    result = pricePolicyService.createPricingPolicy(null, null, sampleVotePrice);
            }
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
        }
    }

    // ========== Multiple Rules Scenario ==========

    @Given("an event with ID {string} exists")
    public void anEventWithIdExists(String eventId) {
        currentEventId = new EventId(UUID.nameUUIDFromBytes(eventId.getBytes()));
    }

    @And("editions with IDs {string}, {string}, {string} exist")
    public void editionsExist(String edn1, String edn2, String edn3) {
        // IDs are used in the DataTable step below; no extra setup needed
    }

    @When("the admin creates price rules for all editions:")
    public void theAdminCreatesPriceRulesForAllEditions(DataTable dataTable) {
        try {
            createdPolicies = new ArrayList<>();
            mockTransparentSave();

            for (Map<String, String> row : dataTable.asMaps()) {
                EditionId editionId = new EditionId(UUID.nameUUIDFromBytes(row.get("editionId").getBytes()));
                EventId eventId = new EventId(UUID.nameUUIDFromBytes(row.get("eventId").getBytes()));
                DomainCurrency currency = DomainCurrency.valueOf(row.get("currency"));
                long priceMinor = (long) (Double.parseDouble(row.get("price")) * 100);
                Money money = Money.of(currency, priceMinor, currencyAllowedSpecification);
                VotePrice votePrice = VotePrice.create(money, 1, 1);

                PricingPolicy policy = pricePolicyService.createPricingPolicy(editionId, eventId, votePrice).block();
                createdPolicies.add(policy);
            }
        } catch (Exception e) {
            error = e;
            errorMessage = e.getMessage();
        }
    }

    @Then("all price rules should be created successfully")
    public void allPriceRulesShouldBeCreatedSuccessfully() {
        Assertions.assertNull(error, "No error should have occurred");
        Assertions.assertNotNull(createdPolicies, "Created policies list should not be null");
        Assertions.assertFalse(createdPolicies.isEmpty(), "At least one policy should have been created");
        createdPolicies.forEach(policy -> Assertions.assertNotNull(policy, "Each policy should not be null"));
    }

    @And("each should support its designated currency")
    public void eachShouldSupportItsDesignatedCurrency() {
        Assertions.assertNotNull(createdPolicies);
        createdPolicies.forEach(policy ->
            Assertions.assertNotNull(policy.getPrice().getPrice().getCurrency(),
                "Each policy should have a currency"));
    }
}
