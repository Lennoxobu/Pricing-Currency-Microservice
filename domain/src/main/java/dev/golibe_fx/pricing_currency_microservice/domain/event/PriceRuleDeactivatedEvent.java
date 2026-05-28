package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;

import java.time.Instant;
import java.util.Objects;

public class PriceRuleDeactivatedEvent extends AbstractDomainEvent {
    private final PricingPolicyId pricingPolicyId;
    private final EditionId editionId;
    private final EventId eventId;
    private final Instant occurredAt;


    public PriceRuleDeactivatedEvent(PricingPolicyId pricingPolicyId, EditionId editionId, EventId eventId, Instant occurredAt) {
        this.pricingPolicyId = Objects.requireNonNull(pricingPolicyId);
        this.editionId = Objects.requireNonNull(editionId);
        this.eventId = Objects.requireNonNull(eventId);
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }


    public PricingPolicyId getPricingPolicyId() {
        return pricingPolicyId;
    }

    public EditionId getEditionId() {
        return editionId;
    }

    public EventId getEventId() {
        return eventId;
    }

    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.PRICE_RULE_DEACTIVATED;
    }

    public String getMessage () {
        return "PriceRuleDeactivatedEvent: {" + "\n" + "PricingPolicyId: " + getPricingPolicyId()
            + "\n" +"EditionId: " + getEditionId() +
            "\n" + "EventId: " + getEventId() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}
