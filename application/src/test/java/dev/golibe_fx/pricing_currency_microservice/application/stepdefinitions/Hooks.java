package dev.golibe_fx.pricing_currency_microservice.application.stepdefinitions;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import io.cucumber.java.Before;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;

/**
 * Cucumber lifecycle hooks and shared no-op step definitions.
 */
public class Hooks extends ApplicationTestData {

    @Before
    public void resetSharedScenarioContext() {
        sharedError = null;
        sharedPricingPolicy = null;
        sharedPolicyResult = null;
    }

    @And("no condition")
    public void noCondition() { /* no-op — placeholder for empty condition cells */ }

    @Given("no precondition")
    public void noPrecondition() { /* no-op — placeholder for empty precondition cells */ }
}
