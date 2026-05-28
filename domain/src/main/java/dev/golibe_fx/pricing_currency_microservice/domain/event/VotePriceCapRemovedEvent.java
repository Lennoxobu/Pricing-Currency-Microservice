package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain event indicating that vote price cap has been removed.
 * <p>
 * This event is published when the maximum purchase limit is removed
 * from the vote pricing configuration, allowing unlimited purchases.
 */
public class VotePriceCapRemovedEvent extends AbstractDomainEvent {

    private final PricingPolicyId pricingPolicyId;
    private final EditionId editionId;
    private final EventId eventId;
    private final int previousCap;
    private final Instant occurredAt;

    public VotePriceCapRemovedEvent(PricingPolicyId pricingPolicyId, EditionId editionId,
                                    EventId eventId, int previousCap, Instant occurredAt) {
        this.pricingPolicyId = Objects.requireNonNull(pricingPolicyId);
        this.editionId = Objects.requireNonNull(editionId);
        this.eventId = Objects.requireNonNull(eventId);
        this.previousCap = previousCap;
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

    public int getPreviousCap() {
        return previousCap;
    }

    @Override
    public Instant occurredAt() {
        return occurredAt;
    }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.VOTE_PRICE_CAP_REMOVED;
    }

    public String getMessage() {
        return "VotePriceCapRemovedEvent: {" + "\n" + "PricingPolicyId: " + getPricingPolicyId()
                + "\n" + "EditionId: " + getEditionId() +
                "\n" + "EventId: " + getEventId() +
                "\n" + "PreviousCap: " + getPreviousCap() +
                "\n" + "occurred at: " + occurredAt() + "}";
    }
}