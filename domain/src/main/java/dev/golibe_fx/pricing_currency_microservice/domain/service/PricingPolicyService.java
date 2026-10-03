package dev.golibe_fx.pricing_currency_microservice.domain.service;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests.CouponPolicyOperationResult;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;

import java.util.Date;
import java.util.List;

/**
 * Domain service interface for managing pricing policy operations.
 *
 * Provides comprehensive CRUD operations and lifecycle management
 * for pricing policies, including vote price configuration,
 * coupon application, and business rule validation.
 */
public interface PricingPolicyService {

    // ========== CRUD Operations ==========

    /**
     * Creates a new pricing policy for the specified edition and event.
     *
     * @param editionId the edition identifier
     * @param eventId the event identifier
     * @param votePrice the initial vote price configuration
     * @return the created pricing policy
     * @throws IllegalArgumentException if any parameter is invalid
     */
    PricingPolicy createPricingPolicy(EditionId editionId, EventId eventId, VotePrice votePrice);


    /**
     * Deletes a pricing policy by its identifier.
     *
     * @param policy the pricing policy identifier
     * @return true if deleted successfully, false if not found
     */

    PricingPolicy deletePricingPolicy(PricingPolicy policy);



    // ========== Vote Price Lifecycle Operations ==========

    /**
     * Updates only the price amount component of vote pricing.
     *
     * @param pricePolicy the pricing policy identifier
     * @param newPriceAmount the new money amount for vote price
     * @return the updated pricing policy
     */
    PricingPolicy updateVotePriceAmount(PricingPolicy pricePolicy, Money newPriceAmount);

    /**
     * Updates the minimum quantity requirement for vote purchases.
     *
     * @param policy the pricing policy identifier
     * @param newMinQty the new minimum quantity requirement
     * @return the updated pricing policy
     */
    PricingPolicy updateVotePriceMinimumQuantity(PricingPolicy policy, int newMinQty);

    /**
     * Updates the step quantity for vote purchases.
     *
     * @param policy the pricing policy identifier
     * @param newStepQty the new step increment for purchases
     * @return the updated pricing policy
     */
    PricingPolicy updateVotePriceStepQuantity(PricingPolicy policy, int newStepQty);

    /**
     * Sets or updates the maximum purchase cap for votes.
     *
     * @param policy the pricing policy identifier
     * @param newCap the new maximum purchase limit
     * @return the updated pricing policy
     */
    PricingPolicy setVotePriceCap(PricingPolicy policy, int newCap);

    /**
     * Removes the maximum purchase cap, allowing unlimited vote purchases.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     */
    PricingPolicy removeVotePriceCap(PricingPolicy policy);

    /**
     * Validates if a given quantity is valid for vote purchase.
     *
     * @param policy the pricing policy identifier
     * @param quantity the quantity to validate
     * @return true if quantity is valid for purchase, false otherwise
     */
    boolean isValidVoteQuantity(PricingPolicy policy, int quantity);



    // ========== Coupon Management Operations ==========


    /**
     * Creates a coupon for a pricing policy with percent based discount.
     *
     * Applies a percentage-based discount to the given pricing policy, valid within
     * the specified date range and restricted to the allowed currencies.
     *
     * @param policy the pricing policy to which the coupon applies
     * @param percentOff the percentage discount as a percentage value in the range 0-100, such as 12.5 for 12.5%
     * @param startDate the date when the coupon becomes valid
     * @param endDate the date when the coupon expires
     * @param allowedCurrencies list of currencies in which the coupon can be applied
     * @return the pricing policy with the coupon applied
     */

    public PricingPolicy createCouponAndApplyCoupon (PricingPolicy policy,String couponCode , String couponName,  Double percentOff, Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies);


    /**
     * Applies a coupon to a pricing policy.
     *
     * @param policy the pricing policy identifier
     * @param coupon the coupon to apply
     * @return the updated pricing policy
     * @throws IllegalStateException if coupon is not redeemable
     */
    PricingPolicy applyCoupon(PricingPolicy policy, Coupons coupon);

    /**
     * Removes the currently applied coupon from a pricing policy.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     */
    PricingPolicy removeCoupon (PricingPolicy policy , Coupons coupon);

    /**
     * Activates the currently applied coupon.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     * @throws IllegalStateException if no coupon is applied
     */
    CouponPolicyOperationResult activateCoupon(PricingPolicy policy , Coupons currentCoupon );

    /**
     * Deactivates the currently applied coupon.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     * @throws IllegalStateException if no coupon is applied
     */
    CouponPolicyOperationResult deactivateCoupon(PricingPolicy  policy,  Coupons currentCoupon );





    // ========== Policy Lifecycle Operations ==========

    /**
     * Activates a pricing policy.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     */
    PricingPolicy activatePricingPolicy(PricingPolicy policy );

    /**
     * Deactivates a pricing policy.
     *
     * @param policy the pricing policy identifier
     * @return the updated pricing policy
     */
    PricingPolicy deactivatePricingPolicy(PricingPolicy policy );


    /**
     * Recovers a pricing policy
     *
     * @param policy the pricing policy
     * @return the recovered price policy
     */

    PricingPolicy recoverPricingPolicy (PricingPolicy policy);


    /**
     * Counts the total number of pricing policies.
     *
     * @return the total count of pricing policies
     */
    long countPricingPolicies();

    /**
     * Counts the number of active pricing policies.
     *
     * @return the count of active pricing policies
     */
    long countActivePricingPolicies();
}
