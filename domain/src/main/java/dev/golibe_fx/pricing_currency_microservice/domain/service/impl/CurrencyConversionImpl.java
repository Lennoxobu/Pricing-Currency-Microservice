package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;

import dev.golibe_fx.pricing_currency_microservice.domain.exception.CurrencyNotAllowedException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.ExchangeRateStore;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default implementation of currency conversion service with comprehensive business logic.
 *
 * Holds a thread-safe cache of exchange rates fetched from outside the domain, and derives
 * inverse and cross rates on demand from what it holds. Rates older than the configured
 * hard maximum age are refused rather than used for pricing.
 *
 * Deciding *when* to refetch is deliberately not this class's concern. It exposes
 * {@link #oldestRateTimestamp()} so the application layer can apply its own staleness
 * policy; the injected clock exists solely for the hard-age safety check.
 *
 * Key characteristics:
 * - Thread-safe rate cache holding only rates that were actually fetched
 * - Inverse and cross rates computed per lookup, never memoised, so a derived rate can
 *   neither outlive nor shadow the rates it was derived from
 * - Currency validation via domain specifications
 * - Conversion fee calculation with a configurable rate
 * - Batch conversion operations
 *
 * @see CurrencyConversionService
 * @see ExchangeRateStore
 * @see CurrencyAllowedSpecification
 * @see DomainCurrency
 * @see Money
 */
public class CurrencyConversionImpl implements CurrencyConversionService, ExchangeRateStore {

    // ========== Configuration Constants ==========
    private static final BigDecimal DEFAULT_CONVERSION_FEE_RATE = new BigDecimal("0.025"); // 2.5%
    private static final Duration DEFAULT_HARD_MAX_AGE = Duration.ofHours(6);
    private static final int SCALE = 4; // Decimal places for monetary amounts
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    // Rates are kept at full precision rather than the monetary scale: rounding a rate such
    // as 1/1450 to four decimal places would distort every amount converted through it.
    private static final MathContext RATE_MATH_CONTEXT = MathContext.DECIMAL64;

    // ========== Collaborators ==========
    private final CurrencyAllowedSpecification currencyAllowedSpec;
    private final Clock clock;
    private final Duration hardMaxAge;

    // ========== Exchange Rate Cache (fetched rates only) ==========
    private final Map<String, CachedRate> exchangeRateCache = new ConcurrentHashMap<>();

    /**
     * A rate together with the time it was stored.
     *
     * Records are implicitly static, so the age check takes the current time and the
     * maximum age as parameters rather than reading them from the enclosing instance.
     */
    private record CachedRate(BigDecimal rate, Instant storedAt) {
        boolean isUnusable(Instant now, Duration hardMaxAge) {
            return now.isAfter(storedAt.plus(hardMaxAge));
        }
    }

    /**
     * Constructs the service using system time and the default hard maximum rate age.
     *
     * @param currencyAllowedSpec specification for currency validation logic
     * @param rates initial exchange rates to seed the cache; must not be null
     * @throws NullPointerException if currencyAllowedSpec or rates is null
     */
    public CurrencyConversionImpl(CurrencyAllowedSpecification currencyAllowedSpec, List<Currency> rates) {
        this(currencyAllowedSpec, rates, Clock.systemUTC(), DEFAULT_HARD_MAX_AGE);
    }

    /**
     * Constructs the service with an explicit time source and hard maximum rate age.
     *
     * Only rates whose target currency satisfies the specification are accepted.
     *
     * @param currencyAllowedSpec specification for currency validation logic
     * @param rates initial exchange rates to seed the cache; must not be null
     * @param clock time source used for the hard-age safety check
     * @param hardMaxAge age beyond which a cached rate must not be used for pricing
     * @throws NullPointerException if any argument is null
     */
    public CurrencyConversionImpl(CurrencyAllowedSpecification currencyAllowedSpec, List<Currency> rates,
                                  Clock clock, Duration hardMaxAge) {
        this.currencyAllowedSpec = Objects.requireNonNull(currencyAllowedSpec, "currencyAllowedSpec must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.hardMaxAge = Objects.requireNonNull(hardMaxAge, "hardMaxAge must not be null");

        applyExchangeRates(Objects.requireNonNull(rates, "List of currency rates must not be null"));
    }


    // ========== Currency Conversion Operations Implementation ==========

    @Override
    public Money convertMoney(Money money, DomainCurrency targetCurrency) {
        Objects.requireNonNull(money, "money must not be null");
        Objects.requireNonNull(targetCurrency, "targetCurrency must not be null");

        if (!currencyAllowedSpec.isSatisfiedBy(targetCurrency)) {
            throw new IllegalArgumentException("Target currency '" + targetCurrency + "' is not allowed");
        }

        if (money.getCurrency().equals(targetCurrency)) {
            return money;
        }

        BigDecimal exchangeRate = getExchangeRate(money.getCurrency(), targetCurrency)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Exchange rate not available for conversion from " + money.getCurrency() +
                        " to " + targetCurrency));

        return convertWithRate(money, targetCurrency, exchangeRate);
    }

    @Override
    public Money convertAmount(Long amount, DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");

        if (amount < 0) {
            throw new IllegalArgumentException("Amount must not be negative");
        }

        try {
            Money sourceMoney = Money.of(fromCurrency, amount, currencyAllowedSpec);
            return convertMoney(sourceMoney, toCurrency);
        } catch (CurrencyNotAllowedException e) {
            throw new IllegalArgumentException("Currency conversion failed: " + e.getMessage(), e);
        }
    }

    @Override
    public Money convertWithRate(Money money, DomainCurrency targetCurrency, BigDecimal exchangeRate) {
        Objects.requireNonNull(money, "money must not be null");
        Objects.requireNonNull(targetCurrency, "targetCurrency must not be null");
        Objects.requireNonNull(exchangeRate, "exchangeRate must not be null");

        if (exchangeRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Exchange rate must be positive");
        }

        if (!currencyAllowedSpec.isSatisfiedBy(targetCurrency)) {
            throw new IllegalArgumentException("Target currency '" + targetCurrency + "' is not allowed");
        }

        if (money.getCurrency().equals(targetCurrency)) {
            return money;
        }

        BigDecimal convertedAmount = money.getValue()
            .multiply(exchangeRate)
            .setScale(SCALE, ROUNDING_MODE);

        try {
            return Money.of(targetCurrency, convertedAmount, currencyAllowedSpec);
        } catch (CurrencyNotAllowedException e) {
            throw new IllegalArgumentException("Currency conversion failed: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Money> batchConvert(Collection<Money> moneyList, DomainCurrency targetCurrency) {
        Objects.requireNonNull(moneyList, "moneyList must not be null");
        Objects.requireNonNull(targetCurrency, "targetCurrency must not be null");

        if (moneyList.isEmpty()) {
            return new ArrayList<>();
        }

        if (!currencyAllowedSpec.isSatisfiedBy(targetCurrency)) {
            throw new IllegalArgumentException("Target currency '" + targetCurrency + "' is not allowed");
        }

        List<Money> results = new ArrayList<>(moneyList.size());
        for (Money money : moneyList) {
            try {
                results.add(convertMoney(money, targetCurrency));
            } catch (Exception e) {
                throw new IllegalArgumentException(
                    "Failed to convert money " + money.getValue() + " " + money.getCurrency() +
                    " to " + targetCurrency + ": " + e.getMessage(), e);
            }
        }
        return results;
    }

    // ========== Exchange Rate Lookup ==========

    /**
     * Resolves a usable rate: direct hit, then the inverse pair, then a cross rate via USD.
     */
    private Optional<BigDecimal> getExchangeRate(DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");

        // Same currency has rate of 1.0
        if (fromCurrency.equals(toCurrency)) {
            return Optional.of(BigDecimal.ONE);
        }

        Optional<CachedRate> found = lookupDirectOrInverse(fromCurrency, toCurrency);

        // Fall back to a cross-rate calculation via USD as base currency
        if (found.isEmpty() && !fromCurrency.equals(DomainCurrency.USD) && !toCurrency.equals(DomainCurrency.USD)) {
            found = deriveCrossRate(fromCurrency, toCurrency, DomainCurrency.USD);
        }

        return found.map(CachedRate::rate);
    }

    /**
     * Direct cache hit, otherwise the reciprocal of the opposite pair.
     *
     * Never derives a cross rate, so it cannot recurse. Entries past the hard maximum age
     * are evicted with a conditional remove, which guards against discarding a fresh rate
     * written by a concurrent refresh. A reciprocal is computed and returned but never
     * written back, and carries its source's timestamp so it cannot outlive it.
     */
    private Optional<CachedRate> lookupDirectOrInverse(DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Instant now = clock.instant(); // read once, so time cannot move mid-lookup

        String directKey = buildRateKey(fromCurrency, toCurrency);
        CachedRate direct = exchangeRateCache.get(directKey);
        if (direct != null) {
            if (!direct.isUnusable(now, hardMaxAge)) {
                return Optional.of(direct);
            }
            exchangeRateCache.remove(directKey, direct);
        }

        String inverseKey = buildRateKey(toCurrency, fromCurrency);
        CachedRate inverse = exchangeRateCache.get(inverseKey);
        if (inverse == null) {
            return Optional.empty();
        }
        if (inverse.isUnusable(now, hardMaxAge)) {
            exchangeRateCache.remove(inverseKey, inverse);
            return Optional.empty();
        }
        if (inverse.rate().compareTo(BigDecimal.ZERO) <= 0) {
            return Optional.empty();
        }

        return Optional.of(new CachedRate(
                BigDecimal.ONE.divide(inverse.rate(), RATE_MATH_CONTEXT),
                inverse.storedAt()));
    }

    /**
     * Calculates a cross rate: (FROM/BASE) * (BASE/TO) = FROM/TO.
     *
     * Built on {@link #lookupDirectOrInverse}, so it cannot recurse into itself. The result
     * carries the older of its two source timestamps, so a cross rate is never treated as
     * fresher than the worst rate it was built from, and is never written back to the cache.
     */
    private Optional<CachedRate> deriveCrossRate(DomainCurrency fromCurrency, DomainCurrency toCurrency,
                                                 DomainCurrency baseCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");

        // If either side is the base currency, the pair is a direct lookup
        if (fromCurrency.equals(baseCurrency)) {
            return lookupDirectOrInverse(baseCurrency, toCurrency);
        }
        if (toCurrency.equals(baseCurrency)) {
            return lookupDirectOrInverse(fromCurrency, baseCurrency);
        }

        Optional<CachedRate> fromToBase = lookupDirectOrInverse(fromCurrency, baseCurrency);
        Optional<CachedRate> baseToTarget = lookupDirectOrInverse(baseCurrency, toCurrency);
        if (fromToBase.isEmpty() || baseToTarget.isEmpty()) {
            return Optional.empty();
        }

        BigDecimal crossRate = fromToBase.get().rate()
                .multiply(baseToTarget.get().rate(), RATE_MATH_CONTEXT);

        Instant oldestSource = fromToBase.get().storedAt().isBefore(baseToTarget.get().storedAt())
                ? fromToBase.get().storedAt()
                : baseToTarget.get().storedAt();

        return Optional.of(new CachedRate(crossRate, oldestSource));
    }

    // ========== Exchange Rate Ingestion Implementation ==========

    @Override
    public boolean updateExchangeRate(Currency fromCurrency, Currency toCurrency, BigDecimal rate) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(rate, "rate must not be null");

        updateExchangeRateInternal(fromCurrency.getCurrency(), toCurrency.getCurrency(), rate);
        return true;
    }

    @Override
    public int applyExchangeRates(List<Currency> rates) {
        Objects.requireNonNull(rates, "rates must not be null");

        int count = 0;
        for (Currency rate : rates) {
            if (currencyAllowedSpec.isSatisfiedBy(rate.getCurrency())) {
                updateExchangeRateInternal(rate.getBaseCurrency(), rate.getCurrency(), rate.getValue());
                count++;
            }
        }
        return count;
    }

    @Override
    public Optional<Instant> oldestRateTimestamp() {
        Instant now = clock.instant();

        return exchangeRateCache.values().stream()
                .filter(cached -> !cached.isUnusable(now, hardMaxAge))
                .map(CachedRate::storedAt)
                .min(Comparator.naturalOrder());
    }

    /**
     * The single place a genuinely fetched rate is stamped with the current time.
     * Derived rates never pass through here, so they cannot acquire a fresh lease.
     */
    private void updateExchangeRateInternal(DomainCurrency fromDomainCurrency, DomainCurrency toDomainCurrency, BigDecimal rate) {
        Objects.requireNonNull(fromDomainCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toDomainCurrency, "toCurrency must not be null");
        Objects.requireNonNull(rate, "rate must not be null");

        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Exchange rate must be positive");
        }

        String rateKey = buildRateKey(fromDomainCurrency, toDomainCurrency);
        exchangeRateCache.put(rateKey, new CachedRate(rate, clock.instant()));
    }


    // ========== Currency Validation Operations Implementation ==========


    /**
     * Checks whether a conversion can be performed right now with the rates currently held.
     *
     * Pure and synchronous: it never triggers a refresh. When the pair is allowed but no
     * usable rate is available it returns false rather than throwing, so a rate outage is
     * visible to callers instead of being reported as a supported conversion that then fails.
     *
     * @param fromCurrency the source currency
     * @param toCurrency the target currency
     * @return true if both currencies are allowed and a usable rate is available
     */
    @Override
    public boolean isConversionPossible(DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");

        if (!currencyAllowedSpec.isSatisfiedBy(fromCurrency) || !currencyAllowedSpec.isSatisfiedBy(toCurrency)) {
            return false;
        }

        return getExchangeRate(fromCurrency, toCurrency).isPresent();
    }

    // ========== Conversion Rate Calculation Implementation ==========

    @Override
    public Optional<BigDecimal> calculateCrossRate(Currency fromCurrency, Currency toCurrency,
                                                   Currency baseCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");

        // Extract DomainCurrency enum from Currency VO
        return deriveCrossRate(fromCurrency.getCurrency(), toCurrency.getCurrency(), baseCurrency.getCurrency())
                .map(CachedRate::rate);
    }

    @Override
    public Money calculateConversionFees(Money money, DomainCurrency targetCurrency) {
        Objects.requireNonNull(money, "money must not be null");
        Objects.requireNonNull(targetCurrency, "targetCurrency must not be null");

        // No fee for same currency
        if (money.getCurrency().equals(targetCurrency)) {
            try {
                return Money.zero(money.getCurrency(), currencyAllowedSpec);
            } catch (CurrencyNotAllowedException e) {
                throw new IllegalArgumentException("Currency not allowed: " + e.getMessage(), e);
            }
        }

        // Calculate fee as percentage of amount
        BigDecimal amount = money.getValue();
        BigDecimal feeAmount = amount.multiply(DEFAULT_CONVERSION_FEE_RATE)
            .setScale(SCALE, ROUNDING_MODE);

        try {
            return Money.of(money.getCurrency(), feeAmount, currencyAllowedSpec);
        } catch (CurrencyNotAllowedException e) {
            throw new IllegalArgumentException("Currency not allowed for fee calculation: " + e.getMessage(), e);
        }
    }

    // ========== Private Helper Methods ==========

    /**
     * Builds a unique key for exchange rate caching.
     *
     * @param fromDomainCurrency source currency
     * @param toDomainCurrency target currency
     * @return cache key string
     */
    private String buildRateKey(DomainCurrency fromDomainCurrency, DomainCurrency toDomainCurrency) {
        return fromDomainCurrency.name() + "_TO_" + toDomainCurrency.name();
    }

}
