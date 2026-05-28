package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.util.Objects;
import java.util.Optional;

/**
 * Value object representing vote pricing configuration for voting events.
 *
 * Encapsulates the pricing structure for votes including base price,
 * minimum quantity requirements, step increments, and optional caps.
 * Used within pricing policies to define how votes are priced and sold.
 */
public final class VotePrice {

    /**
     * The base price per vote unit.
     */
    private final Money price;

    /**
     * Minimum quantity of votes that must be purchased.
     */
    private final int minQty;

    /**
     * Step increment for vote quantity purchases.
     * Votes can only be purchased in multiples of this value.
     */
    private final int stepQty;

    /**
     * Optional maximum limit on vote purchases.
     * If present, users cannot purchase more than this amount.
     */
    private final Optional<Integer> cap;


    /**
     * Creates a new vote price configuration.
     *
     * @param price the base price per vote unit
     * @param minQty minimum quantity of votes that must be purchased
     * @param stepQty step increment for vote quantity purchases
     * @param cap optional maximum limit on vote purchases
     */
    private  VotePrice(Money price,
                     int minQty,
                     int stepQty,
                     Optional<Integer> cap) {

        this.price = Objects.requireNonNull(price, "price");
        this.minQty = validatePositive(minQty, "minQty");
        this.stepQty = validatePositive(stepQty, "stepQty");
        this.cap = cap != null ? cap : Optional.empty();

        // Validate cap if present
        if (this.cap.isPresent() && this.cap.get() < minQty) {
            throw new IllegalArgumentException("Cap must be greater than or equal to minQty");
        }
    }

    /**
     * Factory method to create a basic vote price configuration without cap.
     *
     * @param price the base price per vote unit
     * @param minQty minimum quantity of votes that must be purchased
     * @param stepQty step increment for vote quantity purchases
     * @return new VotePrice instance without cap
     */
    public static VotePrice create(Money price, int minQty, int stepQty) {
        return new VotePrice(price, minQty, stepQty, Optional.empty());
    }

    /**
     * Factory method to create a vote price configuration with cap.
     *
     * @param price the base price per vote unit
     * @param minQty minimum quantity of votes that must be purchased
     * @param stepQty step increment for vote quantity purchases
     * @param cap maximum limit on vote purchases
     * @return new VotePrice instance with cap
     */
    public static VotePrice createWithCap(Money price, int minQty, int stepQty, Integer  cap) {

        if (cap == null)
               return create(price, minQty, stepQty);

        return new VotePrice(price, minQty, stepQty, Optional.of(cap));
    }

    /**
     * Validates that a value is positive.
     *
     * @param value the value to validate
     * @param fieldName the name of the field for error messages
     * @return the validated value
     * @throws IllegalArgumentException if value is not positive
     */
    private static int validatePositive(int value, String fieldName) {
        if (value <= 0) {
            throw new IllegalArgumentException(fieldName + " must be positive");
        }
        return value;
    }


    //.............Getters

    /**
     * Gets the base price per vote unit.
     *
     * @return the money amount representing the price per vote
     */
    public Money getPrice() {
        return price;
    }

    /**
     * Gets the minimum quantity of votes that must be purchased.
     *
     * @return the minimum vote quantity required for purchase
     */
    public int getMinQty() {
        return minQty;
    }

    /**
     * Gets the step increment for vote quantity purchases.
     *
     * Votes can only be purchased in multiples of this value.
     * For example, if stepQty is 5, votes can be purchased in
     * quantities of 5, 10, 15, 20, etc.
     *
     * @return the step increment for vote purchases
     */
    public int getStepQty() {
        return stepQty;
    }

    /**
     * Gets the optional maximum limit on vote purchases.
     *
     * If present, users cannot purchase more than this amount of votes.
     * If empty, there is no upper limit on vote purchases.
     *
     * @return Optional containing the maximum vote limit, or empty if no limit
     */
    public Optional<Integer> getCap() {
        return cap;
    }







    //............... Business Behaviours
    /**
     * Returns a new VotePrice instance with updated price.
     *
     * @param newPrice the new price per vote unit
     * @return new VotePrice instance with updated price
     */
    public VotePrice withPrice(Money newPrice) {
        return new VotePrice(newPrice, this.minQty, this.stepQty, this.cap);
    }

    /**
     * Returns a new VotePrice instance with updated minimum quantity.
     *
     * @param newMinQty the new minimum quantity requirement
     * @return new VotePrice instance with updated minimum quantity
     */
    public VotePrice withMinQty(int newMinQty) {
        return new VotePrice(this.price, newMinQty, this.stepQty, this.cap);
    }

    /**
     * Returns a new VotePrice instance with updated step quantity.
     *
     * @param newStepQty the new step increment for purchases
     * @return new VotePrice instance with updated step quantity
     */
    public VotePrice withStepQty(int newStepQty) {
        return new VotePrice(this.price, this.minQty, newStepQty, this.cap);
    }

    /**
     * Returns a new VotePrice instance with updated cap.
     *
     * @param newCap the new maximum purchase limit
     * @return new VotePrice instance with updated cap
     */
    public VotePrice withCap(int newCap) {
        return new VotePrice(this.price, this.minQty, this.stepQty, Optional.of(newCap));
    }

    /**
     * Returns a new VotePrice instance with cap removed.
     *
     * @return new VotePrice instance without cap restriction
     */
    public VotePrice withoutCap() {
        return new VotePrice(this.price, this.minQty, this.stepQty, Optional.empty());
    }

    /**
     * Checks equality based on all field values.
     *
     * @param o object to compare with
     * @return true if all fields are equal, false otherwise
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VotePrice votePrice = (VotePrice) o;
        return minQty == votePrice.minQty &&
               stepQty == votePrice.stepQty &&
               Objects.equals(price, votePrice.price) &&
               Objects.equals(cap, votePrice.cap);
    }

    /**
     * Generates hash code based on all field values.
     *
     * @return hash code for this value object
     */
    @Override
    public int hashCode() {
        return Objects.hash(price, minQty, stepQty, cap);
    }

    /**
     * String representation of the vote price configuration.
     *
     * @return string representation including key fields
     */
    @Override
    public String toString() {
        return "VotePrice{" +
               "price=" + price +
               ", minQty=" + minQty +
               ", stepQty=" + stepQty +
               ", cap=" + cap +
               '}';
    }
}
