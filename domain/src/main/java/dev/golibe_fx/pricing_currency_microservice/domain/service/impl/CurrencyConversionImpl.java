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
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default implementation of currency conversion service with comprehensive business logic.
 *
 * Provides robust implementation for currency conversion operations, exchange rate management,
 * and currency validation following DDD principles and hexagonal architecture patterns.
 * Includes proper error handling, caching mechanisms, and business rule validation.
 *
 * Key features:
 * - Thread-safe exchange rate caching with concurrent access
 * - Comprehensive currency validation using domain specifications
 * - Cross-rate calculation for indirect currency conversions
 * - Conversion fee calculation with configurable rates
 * - Batch conversion operations for performance optimization
 * - Proper domain exception handling and meaningful error messages
 *
 * @see CurrencyConversionService
 * @see CurrencyAllowedSpecification
 * @see DomainCurrency
 * @see Currency
 * @see Money
 */
public class CurrencyConversionImpl implements CurrencyConversionService, ExchangeRateStore {

    // ========== Domain Specification Fields ==========
    private final CurrencyAllowedSpecification currencyAllowedSpec;

    // ========== Exchange Rate Cache ==========
    private final Map<String, CachedRate> exchangeRateCache = new ConcurrentHashMap<>();

    private record CachedRate(BigDecimal rate, Instant storedAt) {
        boolean isExpired() {
            return Instant.now().isAfter(storedAt.plusSeconds(CACHE_EXPIRY_MINUTES * 60));
        }
    }

    // ========== Configuration Constants ==========
    private static final BigDecimal DEFAULT_CONVERSION_FEE_RATE = new BigDecimal("0.025"); // 2.5%
    private static final long CACHE_EXPIRY_MINUTES = 90;
    private static final int SCALE = 4; // Decimal places for currency calculations
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    /**
     * Constructs the currency conversion service implementation.
     *
     * Initializes the service with required currency validation specification
     * and seeds the exchange rate cache from the provided rates list.
     * Only rates whose target currency satisfies the specification are accepted.
     *
     * @param currencyAllowedSpec specification for currency validation logic
     * @param rates initial exchange rates to seed the cache; must not be null
     * @throws NullPointerException if currencyAllowedSpec or rates is null
     */
    public CurrencyConversionImpl(CurrencyAllowedSpecification currencyAllowedSpec, List<Currency> rates) {
        this.currencyAllowedSpec = Objects.requireNonNull(currencyAllowedSpec, "currencyAllowedSpec must not be null");

        List<Currency> filteredRates = Objects.requireNonNull(rates, "List of currency rates must not be null")
                .stream()
                .filter(rate -> currencyAllowedSpec.isSatisfiedBy(rate.getCurrency()))
                .toList();

        initializeDefaultExchangeRates(filteredRates);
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

        Optional<BigDecimal> exchangeRateOpt = getExchangeRate(money.getCurrency(), targetCurrency);
        if (exchangeRateOpt.isEmpty()) {
            throw new IllegalArgumentException(
                "Exchange rate not available for conversion from " + money.getCurrency() +
                " to " + targetCurrency);
        }

        return convertWithRate(money, targetCurrency, exchangeRateOpt.get());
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

    // ========== Exchange Rate Operations Implementation ==========

    private Optional<BigDecimal> getExchangeRate(DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");

        // Same currency has rate of 1.0
        if (fromCurrency.equals(toCurrency)) {
            return Optional.of(BigDecimal.ONE);
        }

        String rateKey = buildRateKey(fromCurrency, toCurrency);

        // Atomic single read — rate and timestamp always consistent
        CachedRate cached = exchangeRateCache.get(rateKey);
        if (cached != null && !cached.isExpired()) {
            return Optional.of(cached.rate());
        }
        // Conditional remove guards against evicting a fresh rate written by a concurrent refresh
        if (cached != null) {
            exchangeRateCache.remove(rateKey, cached);
        }

        // Try inverse rate if direct rate not available
        String inverseKey = buildRateKey(toCurrency, fromCurrency);
        CachedRate inverseCached = exchangeRateCache.get(inverseKey);
        if (inverseCached != null && !inverseCached.isExpired()) {
            BigDecimal inverseRate = inverseCached.rate();
            if (inverseRate.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal directRate = BigDecimal.ONE.divide(inverseRate, SCALE, ROUNDING_MODE);
                updateExchangeRateInternal(fromCurrency, toCurrency, directRate);
                return Optional.of(directRate);
            }
        }

        // Try cross-rate calculation via USD as base currency
        if (!fromCurrency.equals(DomainCurrency.USD) && !toCurrency.equals(DomainCurrency.USD)) {
            return calculateCrossRateInternal(fromCurrency, toCurrency, DomainCurrency.USD);
        }

        return Optional.empty();
    }

    @Override
    public boolean updateExchangeRate(Currency fromCurrency, Currency toCurrency, BigDecimal rate) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(rate, "rate must not be null");

        updateExchangeRateInternal(fromCurrency.getCurrency(), toCurrency.getCurrency(), rate);
        return true;
    }


    // Private helper method for internal use with DomainCurrency enum
    private void updateExchangeRateInternal(DomainCurrency fromDomainCurrency, DomainCurrency toDomainCurrency, BigDecimal rate) {
        Objects.requireNonNull(fromDomainCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toDomainCurrency, "toCurrency must not be null");
        Objects.requireNonNull(rate, "rate must not be null");

        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Exchange rate must be positive");
        }

        String rateKey = buildRateKey(fromDomainCurrency, toDomainCurrency);
        exchangeRateCache.put(rateKey, new CachedRate(rate, Instant.now()));
    }



    // ========== Currency Validation Operations Implementation ==========


    /**
     * Checks if conversion between two currencies is possible.
     *
     * @param fromCurrency the source currency
     * @param toCurrency the target currency
     * @return true if conversion is possible, false otherwise
     */
    @Override
    public boolean isConversionPossible(DomainCurrency fromCurrency, DomainCurrency toCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");

        return currencyAllowedSpec.isSatisfiedBy(fromCurrency) && currencyAllowedSpec.isSatisfiedBy(toCurrency);
    }

    // ========== Conversion Rate Calculation Implementation ==========

    @Override
    public Optional<BigDecimal> calculateCrossRate(Currency fromCurrency, Currency toCurrency,
                                                   Currency baseCurrency) {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");

        // Extract DomainCurrency enum from Currency VO
        return calculateCrossRateInternal(fromCurrency.getCurrency(), toCurrency.getCurrency(), baseCurrency.getCurrency());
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

    // Private helper method for internal use with DomainCurrency enum
    private Optional<BigDecimal> calculateCrossRateInternal(DomainCurrency fromDomainCurrency, DomainCurrency toDomainCurrency,
                                                   DomainCurrency baseDomainCurrency) {
        Objects.requireNonNull(fromDomainCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toDomainCurrency, "toCurrency must not be null");
        Objects.requireNonNull(baseDomainCurrency, "baseCurrency must not be null");

        // If either currency is the base currency, use direct rate
        if (fromDomainCurrency.equals(baseDomainCurrency)) {
            return getExchangeRateInternal(baseDomainCurrency, toDomainCurrency);
        }
        if (toDomainCurrency.equals(baseDomainCurrency)) {
            Optional<BigDecimal> rate = getExchangeRateInternal(fromDomainCurrency, baseDomainCurrency);
            return rate.map(r -> BigDecimal.ONE.divide(r, SCALE, ROUNDING_MODE));
        }

        // Calculate cross rate: (FROM/BASE) * (BASE/TO) = FROM/TO
        Optional<BigDecimal> fromToBaseRate = getExchangeRateInternal(fromDomainCurrency, baseDomainCurrency);
        Optional<BigDecimal> baseToTargetRate = getExchangeRateInternal(baseDomainCurrency, toDomainCurrency);

        if (fromToBaseRate.isPresent() && baseToTargetRate.isPresent()) {
            BigDecimal crossRate = fromToBaseRate.get()
                .multiply(baseToTargetRate.get())
                .setScale(SCALE, ROUNDING_MODE);

            // Cache the calculated cross rate for future use
            updateExchangeRateInternal(fromDomainCurrency, toDomainCurrency, crossRate);
            return Optional.of(crossRate);
        }

        return Optional.empty();
    }

    // Cache-only lookup used by calculateCrossRateInternal to avoid recursive cross-rate calls
    private Optional<BigDecimal> getExchangeRateInternal(DomainCurrency fromDomainCurrency, DomainCurrency toDomainCurrency) {
        Objects.requireNonNull(fromDomainCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toDomainCurrency, "toCurrency must not be null");

        // Same currency has rate of 1.0
        if (fromDomainCurrency.equals(toDomainCurrency)) {
            return Optional.of(BigDecimal.ONE);
        }

        String rateKey = buildRateKey(fromDomainCurrency, toDomainCurrency);

        CachedRate cached = exchangeRateCache.get(rateKey);
        if (cached != null && !cached.isExpired()) {
            return Optional.of(cached.rate());
        }
        if (cached != null) {
            exchangeRateCache.remove(rateKey, cached);
        }

        // Try inverse rate if direct rate not available
        String inverseKey = buildRateKey(toDomainCurrency, fromDomainCurrency);
        CachedRate inverseCached = exchangeRateCache.get(inverseKey);
        if (inverseCached != null && !inverseCached.isExpired()) {
            BigDecimal inverseRate = inverseCached.rate();
            if (inverseRate.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal directRate = BigDecimal.ONE.divide(inverseRate, SCALE, ROUNDING_MODE);
                updateExchangeRateInternal(fromDomainCurrency, toDomainCurrency, directRate);
                return Optional.of(directRate);
            }
        }

        return Optional.empty();
    }

    // ========== Exchange Rate Batch Operations Implementation ==========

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

    // ========== Private Helper Methods ==========

    /**
     * Initializes default exchange rates for supported currencies.
     * In production, these would be loaded from an external exchange rate provider.
     */
    private void initializeDefaultExchangeRates(List<Currency> rates) {
        for (Currency rate : rates) {
            updateExchangeRateInternal(rate.getBaseCurrency(), rate.getCurrency(), rate.getValue());
            BigDecimal inverseRate = BigDecimal.ONE.divide(rate.getValue(), MathContext.DECIMAL64);
            updateExchangeRateInternal(rate.getCurrency(), rate.getBaseCurrency(), inverseRate);
        }
    }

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
