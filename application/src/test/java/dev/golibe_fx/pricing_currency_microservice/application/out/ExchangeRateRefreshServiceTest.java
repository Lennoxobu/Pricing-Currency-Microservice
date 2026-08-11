package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.CurrencyConversionImpl;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test suite for ExchangeRateRefreshService.
 *
 * Uses a real CurrencyConversionImpl as the rate store, per the project rule that business
 * objects are not mocked — only the outbound forex provider is stubbed. A shared mutable
 * time source drives both the domain clock and the application TimeProvider so staleness
 * and throttling can be exercised deterministically.
 *
 * @see ExchangeRateRefreshService
 */
@DisplayName("ExchangeRateRefreshService Tests")
class ExchangeRateRefreshServiceTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final Duration STALENESS_THRESHOLD = Duration.ofMinutes(15);
    private static final Duration MIN_RETRY_INTERVAL = Duration.ofMinutes(1);
    private static final Duration HARD_MAX_AGE = Duration.ofHours(6);

    private static final BigDecimal USD_TO_GBP_RATE = new BigDecimal("0.7900");
    private static final BigDecimal USD_TO_NGN_RATE = new BigDecimal("1450.0000");

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.USD, DomainCurrency.GBP, DomainCurrency.NGN));

    private MutableTime time;
    private RecordingForexRateProvider provider;
    private CurrencyConversionImpl rateStore;
    private ExchangeRateRefreshService service;

    @BeforeEach
    void setUp() {
        time = new MutableTime(START);
        provider = new RecordingForexRateProvider();
        rateStore = new CurrencyConversionImpl(currencyAllowedSpec, List.of(), time.clock(), HARD_MAX_AGE);
        service = new ExchangeRateRefreshService(provider, rateStore, time.timeProvider(),
                DomainCurrency.USD, STALENESS_THRESHOLD, MIN_RETRY_INTERVAL);
    }

    private void seedStoreWithUsdRates() {
        rateStore.applyExchangeRates(List.of(
                Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE),
                Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, USD_TO_NGN_RATE)));
    }

    // ========== refreshAllRates ==========

    @Nested
    @DisplayName("refreshAllRates")
    class RefreshAllRatesTests {

        @Test
        @DisplayName("Should fetch from a single base currency rather than one call per currency")
        void shouldFetchFromASingleBaseCurrency() {
            provider.willReturn(
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE),
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, USD_TO_NGN_RATE));

            Integer applied = service.refreshAllRates().block();

            assertEquals(2, applied);
            assertEquals(1, provider.callCount());
            assertEquals(List.of(DomainCurrency.USD), provider.basesRequested());
        }

        @Test
        @DisplayName("Should make fetched rates immediately usable for conversion")
        void shouldMakeFetchedRatesUsableForConversion() {
            provider.willReturn(Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE));

            service.refreshAllRates().block();

            Money converted = rateStore.convertMoney(
                    Money.of(DomainCurrency.USD, 1000L, currencyAllowedSpec), DomainCurrency.GBP);

            assertEquals(0, converted.getValue().compareTo(new BigDecimal("790.0000")));
        }

        @Test
        @DisplayName("Should apply zero rates when the provider returns nothing")
        void shouldApplyZeroRatesWhenProviderReturnsNothing() {
            assertEquals(0, service.refreshAllRates().block());
        }
    }

    // ========== ensureFresh ==========

    @Nested
    @DisplayName("ensureFresh")
    class EnsureFreshTests {

        @Test
        @DisplayName("Should not contact the provider while held rates are fresh")
        void shouldNotContactProviderWhileRatesAreFresh() {
            seedStoreWithUsdRates();

            time.advance(STALENESS_THRESHOLD.minusMinutes(1));
            service.ensureFresh().block();

            assertEquals(0, provider.callCount());
        }

        @Test
        @DisplayName("Should fetch once held rates pass the staleness threshold")
        void shouldFetchOncePastStalenessThreshold() {
            seedStoreWithUsdRates();
            provider.willReturn(Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, new BigDecimal("0.8500")));

            time.advance(STALENESS_THRESHOLD.plusMinutes(1));
            service.ensureFresh().block();

            assertEquals(1, provider.callCount());

            Money converted = rateStore.convertMoney(
                    Money.of(DomainCurrency.USD, 1000L, currencyAllowedSpec), DomainCurrency.GBP);
            assertEquals(0, converted.getValue().compareTo(new BigDecimal("850.0000")));
        }

        @Test
        @DisplayName("Should fetch when the store holds no rates at all")
        void shouldFetchWhenStoreIsEmpty() {
            provider.willReturn(Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE));

            service.ensureFresh().block();

            assertEquals(1, provider.callCount());
        }

        @Test
        @DisplayName("Should share a single provider call across concurrent callers")
        void shouldShareASingleProviderCallAcrossConcurrentCallers() {
            provider.willReturn(Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE));
            provider.withLatency(Duration.ofMillis(200));

            // All five subscribe before the first fetch completes, so they must join it
            Flux.range(0, 5)
                    .flatMap(attempt -> service.ensureFresh())
                    .blockLast();

            assertEquals(1, provider.callCount());
        }

        @Test
        @DisplayName("Should not retry within the minimum retry interval")
        void shouldNotRetryWithinMinimumRetryInterval() {
            // Provider returns nothing, so the store stays empty and therefore stale throughout
            service.ensureFresh().block();
            assertEquals(1, provider.callCount());

            time.advance(MIN_RETRY_INTERVAL.minusSeconds(1));
            service.ensureFresh().block();

            assertEquals(1, provider.callCount(), "attempt inside the throttle window must be skipped");
        }

        @Test
        @DisplayName("Should retry once the minimum retry interval has elapsed")
        void shouldRetryOnceMinimumRetryIntervalHasElapsed() {
            service.ensureFresh().block();
            assertEquals(1, provider.callCount());

            time.advance(MIN_RETRY_INTERVAL.plusSeconds(1));
            service.ensureFresh().block();

            assertEquals(2, provider.callCount());
        }

        @Test
        @DisplayName("Should complete without error when the provider fails")
        void shouldCompleteWithoutErrorWhenProviderFails() {
            provider.willFailWith(new IllegalStateException("provider unreachable"));

            assertDoesNotThrow(() -> service.ensureFresh().block());
        }

        @Test
        @DisplayName("Should keep serving previously held rates when a refresh fails")
        void shouldKeepServingHeldRatesWhenRefreshFails() {
            seedStoreWithUsdRates();
            provider.willFailWith(new IllegalStateException("provider unreachable"));

            time.advance(STALENESS_THRESHOLD.plusMinutes(1));
            service.ensureFresh().block();

            assertTrue(provider.callCount() > 0, "a stale store should have triggered an attempt");

            Money converted = rateStore.convertMoney(
                    Money.of(DomainCurrency.USD, 1000L, currencyAllowedSpec), DomainCurrency.GBP);
            assertEquals(0, converted.getValue().compareTo(new BigDecimal("790.0000")));
        }
    }

    // ========== Test doubles ==========

    /**
     * Single mutable instant shared by the domain clock and the application time provider,
     * so both layers agree on "now" while a test moves time forward.
     */
    private static final class MutableTime {

        private Instant instant;

        private MutableTime(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration amount) {
            this.instant = this.instant.plus(amount);
        }

        Clock clock() {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return instant;
                }
            };
        }

        TimeProvider timeProvider() {
            return () -> instant;
        }
    }

    /**
     * Stub forex provider recording how often it was called and with which base currency.
     */
    private static final class RecordingForexRateProvider implements ForexRateProviderOutputPort {

        private final AtomicInteger callCount = new AtomicInteger();
        private final List<DomainCurrency> basesRequested = Collections.synchronizedList(new ArrayList<>());

        private volatile List<Currency> rates = List.of();
        private volatile RuntimeException failure;
        private volatile Duration latency = Duration.ZERO;

        void willReturn(Currency... returnedRates) {
            this.rates = List.of(returnedRates);
        }

        void willFailWith(RuntimeException error) {
            this.failure = error;
        }

        void withLatency(Duration value) {
            this.latency = value;
        }

        int callCount() {
            return callCount.get();
        }

        List<DomainCurrency> basesRequested() {
            return List.copyOf(basesRequested);
        }

        @Override
        public Mono<Currency> fetchRate(DomainCurrency from, DomainCurrency to) {
            return Mono.empty();
        }

        @Override
        public Flux<Currency> fetchAllRatesFor(DomainCurrency base) {
            Flux<Currency> response = Flux.defer(() -> {
                callCount.incrementAndGet();
                basesRequested.add(base);
                return failure != null ? Flux.<Currency>error(failure) : Flux.fromIterable(rates);
            });

            return latency.isZero() ? response : response.delaySubscription(latency);
        }
    }
}
