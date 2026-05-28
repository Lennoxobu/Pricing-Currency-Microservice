package dev.golibe_fx.pricing_currency_microservice.domain.vo;


import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

public class Currency {

    private final DomainCurrency baseCurrency;
    private final DomainCurrency currency;
    private final BigDecimal value;
    private final Instant timeStamp;



    private Currency(DomainCurrency baseCurrency, DomainCurrency currency, BigDecimal value) {
        this.baseCurrency = Objects.requireNonNull(baseCurrency);
        this.value = Objects.requireNonNull(value);
        this.currency = Objects.requireNonNull(currency);
        this.timeStamp = Instant.now();
    }



    /**
     * Creates a new Currency value object representing an exchange rate.
     *
     * @param baseCurrency the base currency (the currency being priced from)
     * @param currency the target currency (the currency being priced into)
     * @param value the exchange rate value; must be positive
     * @return a new Currency instance
     * @throws NullPointerException if baseCurrency or currency is null
     * @throws IllegalArgumentException if value is null, zero, or negative
     */
    public static Currency createNew(DomainCurrency baseCurrency, DomainCurrency currency, BigDecimal value) {

        Objects.requireNonNull(baseCurrency, "Base currency must not be null");
        Objects.requireNonNull(currency, "Currency must not be null");

        if (Objects.nonNull(value.setScale(4, RoundingMode.HALF_EVEN)) && value.compareTo(BigDecimal.ZERO) > 0) {
            return new Currency(baseCurrency, currency, value);
        } else {
            throw new IllegalArgumentException("Please check value that has been passed");
        }
    }


    public DomainCurrency getBaseCurrency() {
        return baseCurrency;
    }

    public BigDecimal getValue() {
        return value;
    }

    public DomainCurrency getCurrency() {
        return currency;
    }

    public Instant getTimeStamp() { return timeStamp; }


    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Currency currency1)) return false;
        return baseCurrency == currency1.baseCurrency
                && currency == currency1.currency
                && Objects.equals(value, currency1.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(baseCurrency, currency, value);
    }
}

