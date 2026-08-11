package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.service.ExchangeRateStore;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Application service responsible for refreshing live exchange rates.
 *
 * Orchestrates the flow between the outbound forex rate provider port and the domain
 * exchange rate store, keeping the domain isolated from knowledge of the external source.
 *
 * Refresh is on demand rather than scheduled: {@link #ensureFresh()} is called at the
 * use-case entry points that go on to perform a conversion, so rates are current by the
 * time synchronous domain code runs. Deciding when rates are stale lives here, not in the
 * domain — the domain only reports the age of what it holds and enforces its own hard
 * maximum age.
 *
 * Concurrent callers share a single in-flight fetch, and attempts are throttled so an
 * unreachable provider costs one timeout per retry interval rather than one per conversion.
 *
 * @see ForexRateProviderOutputPort
 * @see ExchangeRateStore
 */
public class ExchangeRateRefreshService  {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateRefreshService.class);

    private static final DomainCurrency DEFAULT_BASE_CURRENCY = DomainCurrency.USD;
    private static final Duration DEFAULT_STALENESS_THRESHOLD = Duration.ofMinutes(15);
    private static final Duration DEFAULT_MIN_RETRY_INTERVAL = Duration.ofMinutes(1);

    private final ForexRateProviderOutputPort forexRateProvider;
    private final ExchangeRateStore exchangeRateStore;
    private final TimeProvider timeProvider;
    private final DomainCurrency baseCurrency;
    private final Duration stalenessThreshold;
    private final Duration minRetryInterval;

    private final AtomicReference<Mono<Integer>> inFlightRefresh = new AtomicReference<>();
    private final AtomicReference<Instant> lastAttemptedAt = new AtomicReference<>(Instant.MIN);

    /**
     * Constructs the refresh service with the default base currency and timings.
     *
     * @param forexRateProvider outbound port for fetching live rates
     * @param exchangeRateStore domain store that accepts the pushed rates
     * @param timeProvider time source for staleness and throttle decisions
     * @throws NullPointerException if any argument is null
     */
    public ExchangeRateRefreshService(ForexRateProviderOutputPort forexRateProvider,
                                      ExchangeRateStore exchangeRateStore,
                                      TimeProvider timeProvider) {
        this(forexRateProvider, exchangeRateStore, timeProvider,
                DEFAULT_BASE_CURRENCY, DEFAULT_STALENESS_THRESHOLD, DEFAULT_MIN_RETRY_INTERVAL);
    }

    /**
     * Constructs the exchange rate refresh service.
     *
     * @param forexRateProvider outbound port for fetching live rates
     * @param exchangeRateStore domain store that accepts the pushed rates
     * @param timeProvider time source for staleness and throttle decisions
     * @param baseCurrency currency all rates are fetched against
     * @param stalenessThreshold age at which held rates are considered worth refetching
     * @param minRetryInterval shortest gap allowed between two refresh attempts
     * @throws NullPointerException if any argument is null
     */
    public ExchangeRateRefreshService(ForexRateProviderOutputPort forexRateProvider,
                                      ExchangeRateStore exchangeRateStore,
                                      TimeProvider timeProvider,
                                      DomainCurrency baseCurrency,
                                      Duration stalenessThreshold,
                                      Duration minRetryInterval) {
        this.forexRateProvider = Objects.requireNonNull(forexRateProvider, "forexRateProvider must not be null");
        this.exchangeRateStore = Objects.requireNonNull(exchangeRateStore, "exchangeRateStore must not be null");
        this.timeProvider = Objects.requireNonNull(timeProvider, "timeProvider must not be null");
        this.baseCurrency = Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");
        this.stalenessThreshold = Objects.requireNonNull(stalenessThreshold, "stalenessThreshold must not be null");
        this.minRetryInterval = Objects.requireNonNull(minRetryInterval, "minRetryInterval must not be null");
    }

    /**
     * Refreshes the held rates only when they are stale and a retry is currently allowed.
     *
     * Completes empty without contacting the provider when rates are fresh enough or when
     * the previous attempt was too recent. Never signals an error: a failed refresh leaves
     * the existing rates in place, and it is the domain's hard maximum age that ultimately
     * refuses a conversion.
     *
     * @return Mono completing once rates are as fresh as this call is going to make them
     */
    public Mono<Void> ensureFresh() {
        return Mono.defer(() -> {
            if (!refreshIsDue()) {
                return Mono.<Integer>empty();
            }
            return sharedRefresh();
        }).then();
    }

    /**
     * Fetches all live exchange rates for the configured base currency and applies them
     * to the domain rate store.
     *
     * A single base is sufficient: the domain derives every other pair from these rates
     * via its inverse and cross-rate lookups, so one provider call covers all currencies.
     *
     * @return Mono emitting the total count of rates successfully applied
     */
    public Mono<Integer> refreshAllRates() {
        return forexRateProvider.fetchAllRatesFor(baseCurrency)
                .collectList()
                .map(exchangeRateStore::applyExchangeRates);
    }

    /**
     * True when the held rates are stale and the throttle interval has elapsed.
     */
    private boolean refreshIsDue() {
        Instant now = timeProvider.now();

        Optional<Instant> oldestRate = exchangeRateStore.oldestRateTimestamp();
        boolean stale = oldestRate.isEmpty() || !oldestRate.get().isAfter(now.minus(stalenessThreshold));
        if (!stale) {
            return false;
        }

        return !lastAttemptedAt.get().isAfter(now.minus(minRetryInterval));
    }

    /**
     * Returns the refresh already in progress, or starts one and publishes it so that
     * concurrent callers join it instead of issuing their own provider call.
     */
    private Mono<Integer> sharedRefresh() {
        Mono<Integer> alreadyRunning = inFlightRefresh.get();
        if (alreadyRunning != null) {
            return alreadyRunning;
        }

        Mono<Integer> refresh = refreshAllRates()
                .onErrorResume(error -> {
                    log.warn("Exchange rate refresh from base {} failed: {}", baseCurrency, error.getMessage());
                    return Mono.just(0);
                })
                .doFinally(signal -> inFlightRefresh.set(null))
                .cache();

        if (!inFlightRefresh.compareAndSet(null, refresh)) {
            return inFlightRefresh.get();
        }

        lastAttemptedAt.set(timeProvider.now());
        return refresh;
    }
}
