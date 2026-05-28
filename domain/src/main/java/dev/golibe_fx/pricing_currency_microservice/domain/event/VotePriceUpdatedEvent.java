package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain event indicating that vote price configuration has been updated.
 *
 * This event is published when any aspect of the vote pricing structure
 * is modified, including price amount, quantities, or caps.
 */
public class VotePriceUpdatedEvent extends AbstractDomainEvent {

    private final PricingPolicyId pricingPolicyId;
    private final EditionId editionId;
    private final EventId eventId;
    private final VotePrice oldPrice;
    private final VotePrice newPrice;
    private final String changeType;
    private final Instant occurredAt;

    public VotePriceUpdatedEvent(PricingPolicyId pricingPolicyId, EditionId editionId, EventId eventId,
                                VotePrice oldPrice, VotePrice newPrice, String changeType, Instant occurredAt) {
        this.pricingPolicyId = Objects.requireNonNull(pricingPolicyId);
        this.editionId = Objects.requireNonNull(editionId);
        this.eventId = Objects.requireNonNull(eventId);
        this.oldPrice = Objects.requireNonNull(oldPrice);
        this.newPrice = Objects.requireNonNull(newPrice);
        this.changeType = Objects.requireNonNull(changeType);
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }

    public PricingPolicyId getPricingPolicyId() { return pricingPolicyId; }
    public EditionId getEditionId() { return editionId; }
    public EventId getEventId() { return eventId; }
    public VotePrice getOldPrice() { return oldPrice; }
    public VotePrice getNewPrice() { return newPrice; }
    public String getChangeType() { return changeType; }
    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.VOTE_PRICE_UPDATED;
    }

    public String getMessage () {
        return "VotePriceUpdatedEvent: {" + "\n" + "PricingPolicyId: " + getPricingPolicyId()
            + "\n" +"EditionId: " + getEditionId() +
            "\n" + "EventId: " + getEventId() +
            "\n" + "OldPrice: " + getOldPrice() +
            "\n" + "NewPrice: " + getNewPrice() +
            "\n" + "ChangeType: " + getChangeType() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}