package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.forex;

import dev.golibe_fx.pricing_currency_microservice.application.out.ForexRateProviderOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;



@Component
public class SpringForexRateProviderAdapter implements ForexRateProviderOutputPort {

    private WebClient webclient;



    /**
     * Fetches the current exchange rate between two currencies.
     * <p>
     * Returns an empty Mono when the provider is unreachable or the currency
     * pair is unsupported, allowing the caller to decide on fallback strategy.
     *
     * @param from the source currency
     * @param to   the target currency
     * @return Mono emitting a Currency VO with the live rate, or empty on failure
     */
    @Override
    public Mono<Currency> fetchRate(DomainCurrency from, DomainCurrency to) {
        return null;
    }

    /**
     * Fetches all supported exchange rates relative to a given base currency.
     * <p>
     * Used during bulk cache refresh to populate all known pairs in a single
     * external API call, reducing round trips compared to fetching pairs individually.
     *
     * @param base the base currency for which all rates are fetched
     * @return Flux emitting Currency VOs representing rates against the base currency
     */
    @Override
    public Flux<Currency> fetchAllRatesFor(DomainCurrency base) {
        return null;
    }
}
