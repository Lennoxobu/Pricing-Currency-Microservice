package dev.golibe_fx.pricing_currency_microservice.application.stepdefinitions;

import dev.golibe_fx.pricing_currency_microservice.application.ApplicationTestData;
import dev.golibe_fx.pricing_currency_microservice.domain.service.ExchangeRateStore;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.junit.jupiter.api.Assertions;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

/**
 * Step definitions for currency exchange operations feature.
 *
 * Implements BDD scenarios for UC7 (Currency Exchange Operations)
 * covering price conversion, exchange rate updates, and error handling.
 */
public class currency_exchange_management_feature extends ApplicationTestData {

    private Money sourceMoney;
    private Money convertedMoney;
    private DomainCurrency fromCurrency;
    private DomainCurrency targetCurrency;
    private double expectedNewRate;


    // ========== UC7: Currency conversion ==========

    @Given("a price of {string} in {string} exists")
    public void aPriceOfInExists(String amountStr, String currencyStr) {
        fromCurrency = DomainCurrency.valueOf(currencyStr);
        long minor = (long) (Double.parseDouble(amountStr) * 100);
        sourceMoney = Money.of(fromCurrency, minor, currencyAllowedSpecification);
    }

    @When("the service converts the price to {string}")
    public void theServiceConvertsThePriceTo(String toCurrencyStr) {
        targetCurrency = DomainCurrency.valueOf(toCurrencyStr);
        convertedMoney = currencyConversionService.convertMoney(sourceMoney, targetCurrency);
    }

    @Then("the conversion should be successful")
    public void theConversionShouldBeSuccessful() {
        Assertions.assertNull(sharedError, "No error should have occurred");
        Assertions.assertNotNull(convertedMoney, "Converted money must not be null");
    }

    @And("the converted price should be approximately {string} {word}")
    public void theConvertedPriceShouldBeApproximately(String expectedStr, String currency) {
        long expectedMinor = Math.round(Double.parseDouble(expectedStr) * 100);
        long actualMinor = convertedMoney.getValue().setScale(0, RoundingMode.HALF_UP).longValue();
        Assertions.assertEquals(expectedMinor, actualMinor,
            "Expected ~" + expectedStr + " " + currency + " but was " + convertedMoney.getValue());
    }

    @And("the exchange rate should be recorded")
    public void theExchangeRateShouldBeRecorded() {
        Assertions.assertTrue(
            currencyConversionService.isConversionPossible(fromCurrency, targetCurrency),
            "Conversion should be possible between " + fromCurrency + " and " + targetCurrency);
    }


    // ========== Exchange Rate Updates ==========

    @Given("exchange rate USD to GBP is {double}")
    public void exchangeRateUsdToGbpIs(double rate) {
        ExchangeRateStore store = (ExchangeRateStore) currencyConversionService;
        store.updateExchangeRate(
            Currency.createNew(DomainCurrency.USD, DomainCurrency.USD, BigDecimal.ONE),
            Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, BigDecimal.ONE),
            BigDecimal.valueOf(rate));
        fromCurrency = DomainCurrency.USD;
        targetCurrency = DomainCurrency.GBP;
    }

    @When("admin updates exchange rate to {double}")
    public void adminUpdatesExchangeRateTo(double rate) {
        ExchangeRateStore store = (ExchangeRateStore) currencyConversionService;
        store.updateExchangeRate(
            Currency.createNew(DomainCurrency.USD, DomainCurrency.USD, BigDecimal.ONE),
            Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, BigDecimal.ONE),
            BigDecimal.valueOf(rate));
        expectedNewRate = rate;
    }

    @When("external service pushes updated rate {double}")
    public void externalServicePushesUpdatedRate(double rate) {
        // Goes through the real refresh path rather than pushing into the store directly:
        // the external provider advertises a new rate, the held rates are old enough for a
        // refresh to be due, and ensureFresh() pulls the rate in on demand.
        Mockito.when(mockedForexRateProvider.fetchAllRatesFor(DomainCurrency.USD))
               .thenReturn(Flux.just(
                   Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, BigDecimal.valueOf(rate))));
        Mockito.when(timeProvider.now()).thenReturn(Instant.now().plus(Duration.ofHours(1)));

        exchangeRateRefreshService.ensureFresh().block();
        expectedNewRate = rate;
    }

    @Then("new rate should be applied")
    public void newRateShouldBeApplied() {
        verifyCurrentUsdToGbpRate();
    }

    @Then("rate should be updated automatically")
    public void rateShouldBeUpdatedAutomatically() {
        verifyCurrentUsdToGbpRate();
    }

    private void verifyCurrentUsdToGbpRate() {
        long inputMinor = 10000L; // 100.00 USD
        Money usdMoney = Money.of(DomainCurrency.USD, inputMinor, currencyAllowedSpecification);
        Money result = currencyConversionService.convertMoney(usdMoney, DomainCurrency.GBP);
        long expectedMinor = Math.round(expectedNewRate * inputMinor);
        long actualMinor = result.getValue().setScale(0, RoundingMode.HALF_UP).longValue();
        Assertions.assertEquals(expectedMinor, actualMinor,
            "Expected rate " + expectedNewRate + " to produce " + expectedMinor + " minor units");
    }

    @When("admin attempts invalid rate {double}")
    public void adminAttemptsInvalidRate(double rate) {
        try {
            ExchangeRateStore store = (ExchangeRateStore) currencyConversionService;
            store.updateExchangeRate(
                Currency.createNew(DomainCurrency.USD, DomainCurrency.USD, BigDecimal.ONE),
                Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, BigDecimal.ONE),
                BigDecimal.valueOf(rate));
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @Then("update should fail with validation error")
    public void updateShouldFailWithValidationError() {
        Assertions.assertNotNull(sharedError, "Expected a validation error but none was thrown");
    }


    // ========== Error Handling ==========

    @When("the service attempts to convert from {string} to {string}")
    public void theServiceAttemptsToConvertFromTo(String fromStr, String toStr) {
        try {
            DomainCurrency from = DomainCurrency.valueOf(fromStr);
            DomainCurrency to = DomainCurrency.valueOf(toStr);
            long minor = 10000L;
            sourceMoney = Money.of(from, minor, currencyAllowedSpecification);
            convertedMoney = currencyConversionService.convertMoney(sourceMoney, to);
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @When("the service converts {string} {word} to {word} using rate {string}")
    public void theServiceConvertsUsingRate(String amountStr, String fromStr, String toStr, String rateStr) {
        try {
            DomainCurrency from = DomainCurrency.valueOf(fromStr);
            DomainCurrency to = DomainCurrency.valueOf(toStr);
            long minor = (long) (Double.parseDouble(amountStr) * 100);
            sourceMoney = Money.of(from, minor, currencyAllowedSpecification);
            convertedMoney = currencyConversionService.convertWithRate(
                sourceMoney, to, new BigDecimal(rateStr));
        } catch (Exception e) {
            sharedError = e;
        }
    }

    @Then("conversion should fail with unsupported currency")
    public void conversionShouldFailWithUnsupportedCurrency() {
        Assertions.assertNotNull(sharedError, "Expected a failure but conversion succeeded");
    }

    @Then("conversion should fail with invalid rate error")
    public void conversionShouldFailWithInvalidRateError() {
        Assertions.assertNotNull(sharedError, "Expected a failure but conversion succeeded");
        Assertions.assertTrue(
            sharedError.getMessage().toLowerCase().contains("positive") ||
            sharedError.getMessage().toLowerCase().contains("rate"),
            "Error should mention rate: " + sharedError.getMessage());
    }

    @Then("conversion should fail with validation error")
    public void conversionShouldFailWithValidationError() {
        Assertions.assertNotNull(sharedError, "Expected a failure but conversion succeeded");
    }
}
