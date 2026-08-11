package dev.golibe_fx.pricing_currency_microservice.domain.service;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Domain interface for managing the exchange rate cache.
 *
 * Separates rate ingestion and update concerns from the business
 * conversion operations defined in CurrencyConversionService.
 * Implemented by CurrencyConversionImpl and used exclusively by
 * the application layer's rate refresh mechanism.
 *
 * @see CurrencyConversionService
 */
public interface ExchangeRateStore {

    /**
     * Applies a batch of exchange rates to the internal cache.
     *
     * Only rates for currencies satisfying the allowed currency specification
     * are accepted. Intended to be called by the application layer after
     * fetching live rates from an external provider.
     *
     * @param rates list of Currency value objects representing the rates to apply
     * @return the count of rates successfully applied
     */
    int applyExchangeRates(List<Currency> rates);

    /**
     * Updates the exchange rate between two specific currencies.
     *
     * @param fromCurrency the source currency
     * @param toCurrency   the target currency
     * @param rate         the new exchange rate; must be positive
     * @return true if the update was successful
     * @throws IllegalArgumentException if rate is not positive
     */
    boolean updateExchangeRate(Currency fromCurrency, Currency toCurrency, BigDecimal rate);

    /**
     * Returns the storage time of the oldest rate still usable for pricing.
     *
     * Exposed so the application layer can apply its own staleness policy and decide
     * when to refetch. The domain deliberately makes no such decision — it only reports
     * how old its data is and refuses rates past its own hard maximum age.
     *
     * @return the oldest usable rate's storage time, or empty when no usable rate is held
     */
    Optional<Instant> oldestRateTimestamp();
}
