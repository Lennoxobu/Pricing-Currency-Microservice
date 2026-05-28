package dev.golibe_fx.pricing_currency_microservice.application.usecases;

import dev.golibe_fx.pricing_currency_microservice.application.out.ForexRateProviderOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.service.ExchangeRateStore;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Objects;

/**
 * Application service responsible for refreshing live exchange rates.
 *
 * Orchestrates the flow between the outbound forex rate provider port and
 * the domain exchange rate store. Keeps the domain isolated from
 * knowledge of the external rate source.
 *
 * @see ForexRateProviderOutputPort
 * @see ExchangeRateStore
 */
public class ExchangeRateRefreshService  {

    private final ForexRateProviderOutputPort forexRateProvider;
    private final ExchangeRateStore exchangeRateStore;

    /**
     * Constructs the exchange rate refresh service.
     *
     * @param forexRateProvider outbound port for fetching live rates
     * @param exchangeRateStore domain store that accepts the pushed rates
     * @throws NullPointerException if either argument is null
     */
    public ExchangeRateRefreshService(ForexRateProviderOutputPort forexRateProvider,
                                      ExchangeRateStore exchangeRateStore) {
        this.forexRateProvider = Objects.requireNonNull(forexRateProvider, "forexRateProvider must not be null");
        this.exchangeRateStore = Objects.requireNonNull(exchangeRateStore, "exchangeRateStore must not be null");
    }

    /**
     * Fetches all live exchange rates for every supported currency and applies
     * them to the domain rate store.
     *
     * Iterates over each DomainCurrency as a base, collects all returned rates,
     * then pushes them as a single batch to the store.
     *
     * @return Mono emitting the total count of rates successfully applied
     */
    public Mono<Integer> refreshAllRates() {
        return Flux.fromArray(DomainCurrency.values())
                .flatMap(forexRateProvider::fetchAllRatesFor)
                .collectList()
                .map(exchangeRateStore::applyExchangeRates);
    }
}
