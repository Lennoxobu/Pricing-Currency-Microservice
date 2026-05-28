package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public class CurrencyRateUpdatedEvent extends AbstractDomainEvent {

    private final DomainCurrency fromCurrency;
    private final DomainCurrency toCurrency;
    private final BigDecimal rate;
    private final Instant occuredAt;


    public CurrencyRateUpdatedEvent(DomainCurrency fromCurrency,
                                    DomainCurrency toCurrency,
                                    BigDecimal rate,
                                    Instant occuredAt) {

        this.fromCurrency = Objects.requireNonNull(fromCurrency);
        this.toCurrency = Objects.requireNonNull(toCurrency);
        this.rate = Objects.requireNonNull(rate);
        this.occuredAt = Objects.requireNonNull(occuredAt);
    }


    @Override
    public Instant occurredAt() {
        return occuredAt;
    }

    @Override
    public DomainEventType eventType() {
        return  DomainEventType.CURRENCY_RATE_UPDATED;
    }

    public DomainCurrency getFromCurrency() {
        return fromCurrency;
    }

    public DomainCurrency getToCurrency() {
        return toCurrency;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public Instant getOccuredAt() {
        return occuredAt;
    }

    public String getMessage () {
        return "PriceRuleActivatedEvent: {" + "\n" + "fromCurrency: " + getFromCurrency()
                + "\n" +"toCurrency: " + getToCurrency() +
                "\n" + "occurred at: " + occurredAt() + "\n" +
                "rateAt: "+  getRate() +  "}";
    }
}
