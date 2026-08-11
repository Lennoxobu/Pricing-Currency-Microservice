package dev.golibe_fx.pricing_currency_microservice.domain.aggregate;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.event.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregate root representing a pricing policy for voting events.
 *
 * Encapsulates pricing rules, currency conversion logic, and promotional
 * pricing configurations within the context of an edition and event.
 * Manages lifecycle events and business invariants around pricing validation.
 *
 * @see EditionId
 * @see EventId  
 * @see VotePrice
 */
public final class PricingPolicy {

    /**
     * Status enumeration for pricing policy lifecycle management.
     */
    public enum Status { ACTIVE, DEACTIVATED, DELETED }

    // Business fields
        private final PricingPolicyId id;
        private final EditionId editionId;
        private final EventId eventId;
        private VotePrice price;

        // Replace this with the ID to avoid ORM Entity conflicts
        private Optional<CouponId> appliedCoupon;
        private Status status;

    // Derived read field — see attachEffectivePrice / getEffectivePrice.
    // Deliberately not persisted and not set by either factory, so a policy loaded
    // from the datastore always starts without it.
    private Money effectivePrice;

    // Lifecycle fields
    private Instant createdAt;
    private Instant updatedAt;
    private final  List<DomainEvent> uncommittedEvents = new ArrayList<>();

    /**
     * Private constructor for creating new pricing policies.
     *
     * @param id the unique pricing policy identifier
     * @param editionId the edition this policy applies to
     * @param eventId the event this policy applies to
     * @param price the vote price configuration
     */
    private PricingPolicy(PricingPolicyId id,
                         EditionId editionId,
                         EventId eventId,
                         VotePrice price) {
        this.id = Objects.requireNonNull(id, "id");
        this.editionId = Objects.requireNonNull(editionId, "editionId");
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.price = Objects.requireNonNull(price, "price");
        this.appliedCoupon = Optional.empty();
        this.status = Status.ACTIVE;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    /**
     * Factory method to create a new pricing policy.
     *
     * @param id the unique pricing policy identifier
     * @param editionId the edition this policy applies to
     * @param eventId the event this policy applies to
     * @param price the vote price configuration
     * @return new pricing policy instance
     */
    public static PricingPolicy create(PricingPolicyId id,
                                      EditionId editionId,
                                      EventId eventId,
                                      VotePrice price) {
        PricingPolicy policy = new PricingPolicy(id, editionId, eventId, price);
        policy.recordEvent(new PriceRuleCreatedEvent(id, editionId, eventId , policy.createdAt));
        return policy;
    }

    /**
     * Factory method to rehydrate pricing policy from repository.
     *
     * @param id the unique pricing policy identifier
     * @param editionId the edition this policy applies to
     * @param eventId the event this policy applies to
     * @param price the vote price configuration
     * @param appliedCoupon any applied coupon
     * @param status the current status
     * @param createdAt creation timestamp
     * @param updatedAt last update timestamp
     * @return rehydrated pricing policy instance
     */
    public static PricingPolicy rehydrate(PricingPolicyId id,
                                         EditionId editionId,
                                         EventId eventId,
                                         VotePrice price,
                                         Optional<CouponId> appliedCoupon,
                                         Status status,
                                         Instant createdAt,
                                         Instant updatedAt) {
        PricingPolicy policy = new PricingPolicy(id, editionId, eventId, price);
        policy.appliedCoupon = appliedCoupon;
        policy.status = status;
        policy.createdAt = createdAt;
        policy.updatedAt = updatedAt;
        policy.clearUncommittedEvents();
        return policy;
    }

    // --- Domain behaviors ---


    /**
     * Updates only the base price component of the vote pricing.
     *
     * @param newPriceAmount the new money amount for vote price
     */
    public void updateVotePriceAmount(Money newPriceAmount) {
        Objects.requireNonNull(newPriceAmount, "newPriceAmount");
        VotePrice updatedPrice = this.price.withPrice(newPriceAmount);
        if (!this.price.equals(updatedPrice)) {
            VotePrice oldPrice = this.price;
            this.price = updatedPrice;
            touch();
            recordEvent(new VotePriceUpdatedEvent(id, editionId, eventId, oldPrice, updatedPrice, "PRICE_AMOUNT",getUpdatedAt()));
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "VOTE_PRICE_CHANGED",getUpdatedAt()));
        }
    }

    /**
     * Updates the minimum quantity requirement for vote purchases.
     *
     * @param newMinQty the new minimum quantity requirement
     * @throws IllegalArgumentException if newMinQty is not positive
     */
    public void updateVotePriceMinimumQuantity(int newMinQty) {

        VotePrice updatedPrice = this.price.withMinQty(newMinQty);
        if (!this.price.equals(updatedPrice)) {
            VotePrice oldPrice = this.price;
            this.price = updatedPrice;
            touch();
            recordEvent(new VotePriceUpdatedEvent(id, editionId, eventId, oldPrice, updatedPrice, "MIN_QUANTITY",getUpdatedAt()));
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "VOTE_PRICE_MIN_QTY_CHANGED",getUpdatedAt()));
        }
    }

    /**
     * Updates the step quantity for vote purchases.
     *
     * @param newStepQty the new step increment for purchases
     * @throws IllegalArgumentException if newStepQty is not positive
     */
    public void updateVotePriceStepQuantity(int newStepQty) {

        VotePrice updatedPrice = this.price.withStepQty(newStepQty);
        if (!this.price.equals(updatedPrice)) {
            VotePrice oldPrice = this.price;
            this.price = updatedPrice;
            touch();
            recordEvent(new VotePriceUpdatedEvent(id, editionId, eventId, oldPrice, updatedPrice, "STEP_QUANTITY",getUpdatedAt()));
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "VOTE_PRICE_STEP_CHANGED",getUpdatedAt()));
        }
    }

    /**
     * Sets or updates the maximum purchase cap for votes.
     *
     * @param newCap the new maximum purchase limit
     * @throws IllegalArgumentException if newCap is less than minimum quantity
     */
    public void setVotePriceCap(int newCap) {

        VotePrice updatedPrice = this.price.withCap(newCap);
        if (!this.price.equals(updatedPrice)) {
            VotePrice oldPrice = this.price;
            this.price = updatedPrice;
            touch();
            recordEvent(new VotePriceUpdatedEvent(id, editionId, eventId, oldPrice, updatedPrice, "CAP_SET",getUpdatedAt()));
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "VOTE_PRICE_CAP_SET",getUpdatedAt()));
        }
    }

    /**
     * Removes the maximum purchase cap, allowing unlimited vote purchases.
     */
    public void removeVotePriceCap() {
        if (this.price.getCap().isPresent()) {
            int previousCap = this.price.getCap().get();
            VotePrice oldPrice = this.price;
            this.price = this.price.withoutCap();
            touch();
            recordEvent(new VotePriceCapRemovedEvent(id, editionId, eventId, previousCap, getUpdatedAt()));
            recordEvent(new VotePriceUpdatedEvent(id, editionId, eventId, oldPrice, this.price, "CAP_REMOVED", getUpdatedAt()));
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "VOTE_PRICE_CAP_REMOVED",getUpdatedAt()));
        }



    }




    /**
     * Applies a coupon to this pricing policy.
     *
     * @param coupon the coupon to apply
     */
    public void applyCoupon(CouponId coupon) {
        Objects.requireNonNull(coupon, "coupon");

        this.appliedCoupon = Optional.of(coupon);
        touch();
        recordEvent(new PromoAppliedToPriceEvent(id, editionId, eventId, getUpdatedAt()));
    }


    /**
     * Removes any applied coupon from this pricing policy.
     */
    public void removeCoupon() {
        if (this.appliedCoupon.isPresent()) {
            this.appliedCoupon = Optional.empty();
            touch();
            recordEvent(new PriceRuleUpdatedEvent(id, editionId, eventId, "COUPON_REMOVED",getUpdatedAt()));
        }
    }

    /**
     * Deactivates this pricing policy.
     */
    public void deactivate() {
        if (this.status != Status.DEACTIVATED ) {
            this.status = Status.DEACTIVATED;
            touch();
            recordEvent(new PriceRuleDeactivatedEvent(id , editionId, eventId, getUpdatedAt()));
        }
    }

    /**
     * Reactivates a deactivated pricing policy.
     */
    public void reactivate() {
        if (this.status == Status.DEACTIVATED) {
            this.status = Status.ACTIVE;

            touch();
            recordEvent(new PriceRuleActivatedEvent(id, editionId, eventId, updatedAt));
        }
    }

    /**
     * Soft deletes this pricing policy.
     */
    public void softDelete() {
        if (this.status != Status.DELETED) {
            this.status = Status.DELETED;
            touch();
            recordEvent(new PriceRuleDeletedEvent(id, editionId, eventId, getUpdatedAt()));
        }
    }

    /**
     * Recover Deleted pricing policy
     */
    public void recoverDeletedPolicy () {

        if (this.status == Status.DELETED) {
            this.status = Status.DEACTIVATED;
            touch();
            recordEvent(new PriceRuleUpdatedEvent(id , editionId, eventId, "Price Rule Recovered", getUpdatedAt()));
        }
    }


    /**
     * Updates the last modified timestamp.
     */
    private void touch() {
        this.updatedAt = Instant.now();
    }

    /**
     * Records a domain event for this pricing policy.
     *
     * @param event the domain event to record
     */
    private void recordEvent(DomainEvent event) {
        this.uncommittedEvents.add(event);
    }

    /**
     * Retrieves and clears all uncommitted domain events.
     *
     * @return list of uncommitted domain events
     */
    public List<DomainEvent> pullUncommittedEvents() {
        List<DomainEvent> copy = new ArrayList<>(this.uncommittedEvents);
        clearUncommittedEvents();
        return copy;
    }

    /**
     * Clears all uncommitted domain events.
     */
    private void clearUncommittedEvents() {
        this.uncommittedEvents.clear();
    }

    // --- Derived read state ---

    /**
     * Attaches the coupon-derived price for the current read.
     *
     * Records no domain event and does not touch the stored base price: applying a
     * coupon does not change the price rule, so emitting a price-change event here
     * would be a false signal. The value is never persisted — it exists only for the
     * lifetime of this in-memory instance and is recomputed on the next read.
     *
     * @param effectivePrice the price after an active coupon's discount
     * @throws NullPointerException if effectivePrice is null
     */
    public void attachEffectivePrice(Money effectivePrice) {
        this.effectivePrice = Objects.requireNonNull(effectivePrice, "effectivePrice");
    }

    /**
     * Returns the price a purchaser actually pays.
     *
     * Falls back to the base price when no effective price has been attached, which is
     * the correct answer for a policy with no active coupon.
     *
     * @return the attached effective price, or the base price when none is attached
     */
    public Money getEffectivePrice() {
        return effectivePrice != null ? effectivePrice : price.getPrice();
    }

    // Getters
    public PricingPolicyId getId() { return id; }
    public EditionId getEditionId() { return editionId; }
    public EventId getEventId() { return eventId; }
    public VotePrice getPrice() { return price; }
    public Optional<CouponId> getAppliedCoupon() { return appliedCoupon; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}