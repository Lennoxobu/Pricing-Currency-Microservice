package dev.golibe_fx.pricing_currency_microservice.domain.service;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Domain service interface for currency conversion operations.
 *
 * Provides comprehensive currency conversion capabilities,
 * exchange rate management, and currency validation
 * for the pricing and currency microservice.
 */
public interface CurrencyConversionService {

    // ========== Currency Conversion Operations ==========

    /**
     * Converts money from one currency to another using current exchange rates.
     *
     * Currency validation is enforced using the specification injected at construction time.
     *
     * @param money the money to convert
     * @param targetCurrency the target currency for conversion
     * @return the converted money in target currency
     * @throws IllegalArgumentException if the target currency is not allowed or no rate is available
     */
    Money convertMoney(Money money, DomainCurrency targetCurrency);

    /**
     * Converts a monetary amount between currencies using current exchange rates.
     *
     * Currency validation is enforced using the specification injected at construction time.
     *
     * @param amount the amount to convert
     * @param fromCurrency the source currency
     * @param toCurrency the target currency
     * @return the converted money in target currency
     * @throws IllegalArgumentException if a currency is not allowed or no rate is available
     */
    Money convertAmount(Long amount, DomainCurrency fromCurrency, DomainCurrency toCurrency);

    /**
     * Converts money using a specific exchange rate.
     *
     * Currency validation is enforced using the specification injected at construction time.
     *
     * @param money the money to convert
     * @param targetCurrency the target currency
     * @param exchangeRate the exchange rate to use
     * @return the converted money in target currency
     * @throws IllegalArgumentException if the target currency is not allowed or the rate is not positive
     */
    Money convertWithRate(Money money, DomainCurrency targetCurrency, BigDecimal exchangeRate);

    /**
     * Batch converts multiple money amounts to a target currency.
     *
     * Currency validation is enforced using the specification injected at construction time.
     *
     * @param moneyList list of money amounts to convert
     * @param targetCurrency the target currency for all conversions
     * @return list of converted money amounts
     * @throws IllegalArgumentException if the target currency is not allowed
     */
    List<Money> batchConvert(Collection<Money> moneyList, DomainCurrency targetCurrency);

    // ========== Currency Validation Operations ==========



    /**
    * Checks if conversion between two currencies is possible.
     * @param fromCurrency the source currency
     * @param toCurrency the target currency
     * @return true if conversion is possible, false otherwise
     */
    boolean isConversionPossible(DomainCurrency fromCurrency, DomainCurrency toCurrency);




    // ========== Conversion Rate Calculation ==========

    /**
     * Calculates the cross rate between two currencies via a base currency.
     *
     * @param fromCurrency the source currency
     * @param toCurrency the target currency
     * @param baseCurrency the intermediate base currency
     * @return Optional containing the calculated cross rate
     */
    Optional<BigDecimal> calculateCrossRate(Currency fromCurrency, Currency toCurrency, Currency baseCurrency);



    /**
     * Calculates conversion fees for a given conversion.
     *
     * @param money the money being converted
     * @param targetCurrency the target currency type
     * @return the conversion fee as Money
     */
    Money calculateConversionFees(Money money, DomainCurrency targetCurrency);
}