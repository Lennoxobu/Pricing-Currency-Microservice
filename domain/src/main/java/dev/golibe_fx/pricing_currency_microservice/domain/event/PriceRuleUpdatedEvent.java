package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;

import java.time.Instant;
import java.util.Objects;

public class PriceRuleUpdatedEvent extends AbstractDomainEvent {

    private final PricingPolicyId pricingPolicyId;
    private final EditionId editionId;
    private final EventId eventId;
    private final String changeType;
    private final Instant occurredAt;

    public PriceRuleUpdatedEvent(PricingPolicyId pricingPolicyId, EditionId editionId, EventId eventId, String changeType, Instant occurredAt) {
        this.pricingPolicyId = Objects.requireNonNull(pricingPolicyId);
        this.editionId = Objects.requireNonNull(editionId);
        this.eventId = Objects.requireNonNull(eventId);
        this.changeType = Objects.requireNonNull(changeType);
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }

    public PricingPolicyId getPricingPolicyId() { return pricingPolicyId; }
    public EditionId getEditionId() { return editionId; }
    public EventId getEventId() { return eventId; }
    public String getChangeType() { return changeType; }
    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.PRICE_RULE_UPDATED;
    }

    public String getMessage () {
        return "PriceRuleUpdatedEvent: {" + "\n" + "PricingPolicyId: " + getPricingPolicyId()
            + "\n" +"EditionId: " + getEditionId() +
            "\n" + "EventId: " + getEventId() +
            "\n" + "ChangeType: " + getChangeType() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}
