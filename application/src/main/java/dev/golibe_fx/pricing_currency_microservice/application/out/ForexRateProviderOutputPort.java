package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Outbound port for fetching live forex exchange rates from an external provider.
 *
 * Defines the contract the application layer requires for retrieving current
 * exchange rate data. The infrastructure layer implements this port using REST,
 * WebClient, or any external feed without the application knowing those details.
 *
 * @see Currency
 * @see DomainCurrency
 */
public interface ForexRateProviderOutputPort {

    /**
     * Fetches the current exchange rate between two currencies.
     *
     * Returns an empty Mono when the provider is unreachable or the currency
     * pair is unsupported, allowing the caller to decide on fallback strategy.
     *
     * @param from the source currency
     * @param to   the target currency
     * @return Mono emitting a Currency VO with the live rate, or empty on failure
     */
    Mono<Currency> fetchRate(DomainCurrency from, DomainCurrency to);

    /**
     * Fetches all supported exchange rates relative to a given base currency.
     *
     * Used during bulk cache refresh to populate all known pairs in a single
     * external API call, reducing round trips compared to fetching pairs individually.
     *
     * @param base the base currency for which all rates are fetched
     * @return Flux emitting Currency VOs representing rates against the base currency
     */
    Flux<Currency> fetchAllRatesFor(DomainCurrency base);
}
