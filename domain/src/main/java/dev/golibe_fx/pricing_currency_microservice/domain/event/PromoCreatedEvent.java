package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.time.Instant;
import java.util.Objects;

public class PromoCreatedEvent extends AbstractDomainEvent {

    private final String promoId;
    private final String promoName;
    private final Instant occurredAt;

    public PromoCreatedEvent(String promoId, String promoName, Instant occurredAt) {
        this.promoId = Objects.requireNonNull(promoId);
        this.promoName = Objects.requireNonNull(promoName);
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }

    public String getPromoId() { return promoId; }
    public String getPromoName() { return promoName; }
    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.PROMO_CREATED;
    }

    public String getMessage () {
        return "PromoCreatedEvent: {" + "\n" + "Id: " + getPromoId()
            + "\n" +"Name: " + getPromoName() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}
