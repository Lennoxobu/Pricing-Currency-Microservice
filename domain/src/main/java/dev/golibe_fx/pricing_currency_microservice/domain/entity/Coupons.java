package dev.golibe_fx.pricing_currency_microservice.domain.entity;

import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.event.PromoExpiredEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.event.PromoRedeemEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.event.PromoUpdatedEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;

import java.time.Instant;
import java.util.*;

/**
 * representing promotional coupons in the pricing system.
 *
 * Encapsulates coupon data and business logic for validation.
 * State changes are managed by the PricingPolicy aggregate root.
 */
public final class Coupons {

    //..........Business Fields


    private final CouponId id;
    private  String name;
    private  String code;
    private  CouponPromoType type;
    private  Optional<Money> amount_off;
    private  Optional<Double> percent_off;
    private  Optional<Date> start_date;
    private  Optional<Date> end_date;
    private  int max_users;
    private int times_used;
    private List<DomainCurrency> currencies_allowed;
    private  boolean isActive;


    //......... Life cycle fields

    private  Instant createdAt;
    private  Instant updatedAt;
    private final List<DomainEvent> uncommittedEvents = new ArrayList<>();





    //......Constructors

    /**
     * Creates a coupon instance with all parameters.
     * For the use of New  instances
     *
     *
     * @param id  used to identify coupon object
     * @param code unique identifier for the coupon
     * @param name display name of the coupon
     * @param type the promotional type of the coupon
     * @param amount_off optional fixed discount amount
     * @param percent_off optional percentage discount, expressed as a percentage value such as 12.5 for 12.5%
     * @param start_date optional activation start date
     * @param end_date optional expiration end date
     * @param max_users maximum number of users who can use this coupon
     * @param times_used current count of coupon usage
     * @param currencies_allowed list of allowed currencies
     * @param isActive whether the coupon is currently active
     */


    private Coupons(
            CouponId id,
            String code,
            String name,
            CouponPromoType type,
            Optional<Money> amount_off,
            Optional<Double> percent_off,
            Optional<Date> start_date,
            Optional<Date> end_date,
            int max_users,
            int times_used,
            List<DomainCurrency> currencies_allowed,
            boolean isActive) {

        this.id = Objects.requireNonNull(id);
        this.code = Objects.requireNonNull(code);
        this.name = Objects.requireNonNull(name);
        this.type = Objects.requireNonNull(type);
        this.amount_off = amount_off != null ? amount_off : Optional.empty();
        this.percent_off = percent_off != null ? percent_off : Optional.empty();
        this.start_date = start_date != null ? start_date : Optional.empty();
        this.end_date = end_date != null ? end_date : Optional.empty();
        this.max_users = max_users;
        this.times_used = times_used;
        this.currencies_allowed = currencies_allowed;
        this.isActive = isActive;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }


    /**
     * Factory method to create a inactive coupon with basic parameters.
     *
     * @param code unique identifier for the coupon
     * @param name display name of the coupon
     * @param type the promotional type of the coupon
     * @param max_users maximum number of users who can use this coupon
     * @return new inactive coupon instance
     */
    public static Coupons createNew(
                                    String code,
                                    String name,
                                    CouponPromoType type,
                                    int max_users) {
        UUID id = UUID.randomUUID();
        return new Coupons(new CouponId(id) ,  code, name, type, Optional.empty(), Optional.empty(),
                          Optional.empty(), Optional.empty(), max_users, 0, null, false);
    }


    /**
     * Factory method to rehydrate pricing policy from repository.
     *  @param code unique identifier for the coupon
     *  @param name display name of the coupon
     *  @param type the promotional type of the coupon
     *  @param amount_off optional fixed discount amount
     *  @param percent_off optional percentage discount, expressed as a percentage value such as 12.5 for 12.5%
     *  @param start_date optional activation start date
     *  @param end_date optional expiration end date
     *  @param max_users maximum number of users who can use this coupon
     *  @param times_used current count of coupon usage
     *  @param currencies_allowed list of allowed currencies
     *  @param isActive whether the coupon is currently active
     *  @param createdAt creation timestamp
     *  @param updatedAt last update timestamp
     */
    public static Coupons  rehydrate (CouponId id,
                                      String code,
                                      String name,
                                      CouponPromoType type,
                                      Optional<Money> amount_off,
                                      Optional<Double> percent_off,
                                      Optional<Date> start_date,
                                      Optional<Date> end_date,
                                      int max_users,
                                      int times_used,
                                      List<DomainCurrency> currencies_allowed,
                                      boolean isActive,
                                      Instant createdAt,
                                      Instant updatedAt) {
        Coupons coupon = new Coupons(id, code, name, type,
                amount_off, percent_off, start_date, end_date,
                max_users, times_used, currencies_allowed, isActive);

        coupon.createdAt = createdAt;
        coupon.updatedAt = updatedAt;
        coupon.clearUncommittedEvents();

        return coupon;

    }

    //..........Entity Factory Methods

    /**
     * Returns a  coupon instance with the specified fixed amount discount.
     *
     * @param amountOff the Money value to discount
     * @return coupon instance with the amount discount set
     */
    public Coupons withAmountOff(Money amountOff) {
         this.amount_off = Optional.of(amountOff);
         touch();
        recordEvent (new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

         return this;

    }

    /**
     * Returns a  coupon instance with the specified percentage discount.
     *
     * @param percentOff the percentage value to discount, such as 12.5 for 12.5%, or null to clear it
     * @return coupon instance with the percentage discount set
     */
    public Coupons withPercentOff(Double percentOff) {

        this.percent_off = Optional.ofNullable(percentOff);
        touch();
        recordEvent(new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }

    /**
     * Returns a  coupon instance with the specified activation start date.
     *
     * @param startDate the date when the coupon becomes active
     * @return coupon instance with the start date set
     */
    public Coupons withStartDate(Date startDate) {

        this.start_date =  Optional.of(startDate);
        touch();
        recordEvent(new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }

    /**
     * Returns a coupon instance with the specified expiration end date.
     *
     * @param endDate the date when the coupon expires
     * @return coupon instance with the end date set
     */
    public Coupons withEndDate(Date endDate) {

        this.end_date = Optional.of(endDate);
        touch();
       recordEvent (new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }

    /**
     * Returns a  coupon instance with the specified allowed currencies.
     *
     * @param allowedCurrencies the list of currencies where coupon is valid
     * @return coupon instance with the allowed currencies set
     */
    public Coupons withAllowedCurrencies(List<DomainCurrency> allowedCurrencies) {
         this.currencies_allowed = allowedCurrencies;
        touch();
       recordEvent (new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }

    /**
     * Returns a  coupon instance with updated active status.
     *
     * @param isActive the new active status
     * @return coupon instance with the active status set
     */
    public Coupons withActiveStatus(boolean isActive) {

        this.isActive = isActive;
        touch();
       recordEvent (new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }

    /**
     * Returns a  coupon instance with updated redemption count.
     *
     * @param timesUsed the new redemption count
     * @return coupon instance with the redemption count set
     */
    public Coupons withTimesUsed(int timesUsed) {
        this.times_used = timesUsed;
        touch();
       recordEvent (new PromoUpdatedEvent(id.toString(), this.name , this.updatedAt));

        return this;

    }


    /**
     * Activates the currently applied coupon.
     *
     */
    public Coupons activateCoupon() {
        if (!this.isActive()) {
            Coupons activatedCoupon = this.withActiveStatus(true);
            touch();
            recordEvent(new PromoUpdatedEvent(this.getCode(), this.getName(), this.updatedAt));
            return activatedCoupon;
        }

        return this;

    }

    /**
     * NEED TO MOVE METHOD
     * Deactivates the currently applied coupon.
     *
     */
    public Coupons deactivateCoupon() {


        if (this.isActive()) {
            Coupons deactivatedCoupon = this.withActiveStatus(false);
            touch();
            recordEvent(new PromoUpdatedEvent(this .getCode(), this.getName(), this.updatedAt));
            return deactivatedCoupon;
        }
        return this;
    }




    //..........Getters

    /**
     * Gets the display name of the coupon.
     *
     * @return the coupon name
     */
    public String getName() { return name; }

    /**
     * Gets the unique identifier code for the coupon.
     *
     * @return the coupon code
     */
    public String getCode() { return code; }

    /**
     * Gets the promotional type of the coupon.
     *
     * @return the coupon promotional type
     */
    public CouponPromoType getType() {return type;}

    /**
     * Gets the fixed amount discount value.
     *
     * @return Optional containing the amount off, empty if not applicable
     */
    public Optional<Money> getAmountOff() {return amount_off;}

    /**
     * Gets the percentage discount value.
     *
     * @return Optional containing the percent off, empty if not applicable
     */
    public Optional<Double> getPercentOff() { return percent_off;}

    /**
     * Gets the coupon activation start date.
     *
     * @return Optional containing the start date, empty if no restriction
     */
    public Optional<Date> getStart_date() {return start_date;}

    /**
     * Gets the coupon expiration end date.
     *
     * @return Optional containing the end date, empty if no expiration
     */
    public Optional<Date> getEnd_date() {return end_date;}

    /**
     * Gets the maximum number of users allowed to use this coupon.
     *
     * @return the maximum user limit
     */
    public int getMax_users() {return max_users;}

    /**
     * Gets the current count of coupon usage.
     *
     * @return the number of times this coupon has been used
     */
    public int getTimes_used() {return times_used;}

    /**
     * Gets the active status of the coupon.
     *
     * @return true if the coupon is active, false otherwise
     */
    public boolean isActive() { return isActive; }

    /**
     * Gets the list of allowed currencies for the coupon.
     *
     * @return the list of currencies where coupon is valid
     */
    public List<DomainCurrency> getCurrencies_allowed() { return currencies_allowed; }


    /**
     * Gets Id for coupons
     */

    public CouponId  getId () { return this.id;}

    /**
     * Gets the creation timestamp of the coupon.
     *
     * @return the instant the coupon was created
     */
    public Instant getCreatedAt() { return createdAt; }

    /**
     * Gets the last update timestamp of the coupon.
     *
     * @return the instant the coupon was last updated
     */
    public Instant getUpdatedAt() { return updatedAt; }



    //..... Helper methods

    /**
     * Updates the last modified timestamp.
     */

    private void touch () {
        this.updatedAt = Instant.now();
    }


    /**
     * Clears all uncommitted domain events.
     */
    private void clearUncommittedEvents() {
        this.uncommittedEvents.clear();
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
     * Records a domain event for this pricing policy.
     *
     * @param event the domain event to record
     */
    private void recordEvent(DomainEvent event) {
        this.uncommittedEvents.add(event);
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
        Coupons coupons = (Coupons) o;
        return max_users == coupons.max_users &&
               times_used == coupons.times_used &&
               isActive == coupons.isActive &&
               Objects.equals(name, coupons.name) &&
               Objects.equals(code, coupons.code) &&
               Objects.equals(type, coupons.type) &&
               Objects.equals(amount_off, coupons.amount_off) &&
               Objects.equals(percent_off, coupons.percent_off) &&
               Objects.equals(start_date, coupons.start_date) &&
               Objects.equals(end_date, coupons.end_date) &&
               Objects.equals(currencies_allowed, coupons.currencies_allowed) && Objects.equals(id, coupons.id);
    }

    /**
     * Generates hash code based on all field values.
     *
     * @return hash code for this value object
     */
    @Override
    public int hashCode() {
        return Objects.hash(id, name, code, type, amount_off, percent_off, start_date,
                          end_date, max_users, times_used, currencies_allowed, isActive);
    }

    /**
     * String representation of the coupon.
     *
     * @return string representation including key fields
     */
    @Override
    public String toString() {
        return "Coupons{" +
                "ID=" + id + '\'' +
               "code='" + code + '\'' +
               ", name='" + name + '\'' +
               ", type=" + type +
               ", isActive=" + isActive +
               ", times_used=" + times_used +
               ", max_users=" + max_users +
               '}';
    }

}
