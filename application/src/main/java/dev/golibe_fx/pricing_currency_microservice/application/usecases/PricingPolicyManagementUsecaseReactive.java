package dev.golibe_fx.pricing_currency_microservice.application.usecases;

import dev.golibe_fx.pricing_currency_microservice.application.in.result.BatchCouponOperationResult;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Application use case interface for managing pricing policies.
 *
 * Defines reactive operations for the complete lifecycle of pricing policies
 * including creation, updates, activation/deactivation, promotion management,
 * and validation. All operations return reactive types (Mono/Flux) for
 * asynchronous, non-blocking execution.
 *
 * @see PricingPolicy
 */
public interface PricingPolicyManagementUsecaseReactive {

    // ========== UC1: Create Price Rule ==========

    /**
     * Creates a new pricing policy for an event edition.
     *
     * This operation implements UC1: Create Price Rule. Creates a new pricing
     * policy with the specified vote price configuration for an event edition.
     *
     * @param editionId the edition identifier
     * @param eventId the event identifier
     * @param votePrice the vote price configuration
     * @return Mono emitting the created pricing policy
     */
    Mono<PricingPolicy> createPricingPolicy( EditionId editionId, EventId eventId, VotePrice votePrice);

    /**
     * Creates a new pricing policy with an applied coupon.
     *
     * This operation creates a pricing policy and immediately applies a
     * promotional coupon to it.
     *
     * @param editionId the edition identifier
     * @param eventId the event identifier
     * @param votePrice the vote price configuration
     * @param coupon the coupon to apply
     * @return Mono emitting the created pricing policy with applied coupon
     */
    Mono<PricingPolicy> createPricingPolicyWithCoupon(EditionId editionId, EventId eventId,
                                                       VotePrice votePrice, Coupons coupon);

    // ========== UC2: Update Price Rule ==========

    /**
     * Updates the vote price amount for an existing pricing policy.
     *
     * This operation implements part of UC2: Update Price Rule. Updates only
     * the base price amount while maintaining other pricing configurations.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newPriceAmount the new vote price amount
     * @return Mono emitting the updated pricing policy
     */
    Mono<PricingPolicy> updateVotePriceAmount(PricingPolicyId pricingPolicyId, Money newPriceAmount);

    /**
     * Updates the minimum quantity requirement for vote purchases.
     *
     * This operation implements part of UC2: Update Price Rule. Updates the
     * minimum number of votes that can be purchased in a single transaction.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newMinQty the new minimum quantity
     * @return Mono emitting the updated pricing policy
     */
    Mono<PricingPolicy> updateVotePriceMinimumQuantity(PricingPolicyId pricingPolicyId, int newMinQty);

    /**
     * Updates the step quantity for vote purchases.
     *
     * This operation implements part of UC2: Update Price Rule. Updates the
     * increment step for vote purchases (e.g., votes can only be purchased
     * in multiples of this step).
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newStepQty the new step quantity
     * @return Mono emitting the updated pricing policy
     */
    Mono<PricingPolicy> updateVotePriceStepQuantity(PricingPolicyId pricingPolicyId, int newStepQty);

    /**
     * Updates multiple pricing parameters in a single operation.
     *
     * This operation allows updating price amount, minimum quantity, and
     * step quantity in one atomic operation.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newPriceAmount the new vote price amount (optional)
     * @param newMinQty the new minimum quantity (optional)
     * @param newStepQty the new step quantity (optional)
     * @return Mono emitting the updated pricing policy
     */
    Mono<PricingPolicy> updateVotePriceConfiguration(PricingPolicyId pricingPolicyId,
                                                      Money newPriceAmount,
                                                      Integer newMinQty,
                                                      Integer newStepQty);

    // ========== UC3: Activate Price Rule ==========

    /**
     * Activates a pricing policy, making it available for retrieval.
     *
     * This operation implements UC3: Activate Price Rule. Activates a
     * deactivated pricing policy, making it available for end users.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the activated pricing policy
     */
    Mono<PricingPolicy> activatePricingPolicy(PricingPolicyId pricingPolicyId);

    /**
     * Activates multiple pricing policies in bulk.
     *
     * This operation allows batch activation of pricing policies, useful
     * for event-based or scheduled activations.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting all activated pricing policies
     */
    Flux<PricingPolicy> activatePricingPolicies(Flux<PricingPolicyId> pricingPolicyIds);

    // ========== UC4: Deactivate Price Rule ==========

    /**
     * Deactivates a pricing policy, hiding it from retrieval.
     *
     * This operation implements UC4: Deactivate Price Rule. Deactivates an
     * active pricing policy, making it unavailable for end users.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the deactivated pricing policy
     */
    Mono<PricingPolicy> deactivatePricingPolicy(PricingPolicyId pricingPolicyId);

    /**
     * Deactivates multiple pricing policies in bulk.
     *
     * This operation allows batch deactivation of pricing policies, useful
     * for event-based or scheduled deactivations.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting all deactivated pricing policies
     */
    Flux<PricingPolicy> deactivatePricingPolicies(Flux<PricingPolicyId> pricingPolicyIds);

    /**
     * Soft deletes a pricing policy.
     *
     * This operation marks a pricing policy as deleted without physically
     * removing it from the system, preserving audit trail.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the soft-deleted pricing policy
     */
    Mono<PricingPolicy> softDeletePricingPolicy(PricingPolicyId pricingPolicyId);


    /**
     * Recover soft deleted pricing policy
     *
     * This operation recovers pricing policy by unmarking the pricing policy and setting the policy to deactivated
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the recovered pricing policy
     */

    Mono<PricingPolicy> recoverPricingPolicy (PricingPolicyId pricingPolicyId);



    // ========== UC5: Apply Promotion to Price Rule ==========

    /**
     * Applies a coupon to an existing pricing policy.
     *
     * This operation implements UC5: Apply Promotion to Price Rule. Applies
     * a promotional coupon to modify the effective pricing.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param couponId the coupon to apply
     * @return Mono emitting the pricing policy with applied coupon
     */
    Mono<PricingPolicy>
    applyCoupon(PricingPolicyId pricingPolicyId, CouponId  couponId);

    /**
     * Removes the currently applied coupon from a pricing policy.
     *
     * This operation removes any promotional discount, reverting to the
     * base pricing configuration.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with coupon removed
     */
    Mono<PricingPolicy> removeCoupon(PricingPolicyId pricingPolicyId ,  CouponId couponId);

    /**
     * Activates the currently applied coupon.
     *
     * This operation activates a previously applied but inactive coupon,
     * enabling its discount to take effect.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with activated coupon
     */
    Mono<PricingPolicy> activateCouponWithPricingPolicy (PricingPolicyId pricingPolicyId ,  CouponId couponId);

    /**
     * Deactivates the currently applied coupon.
     *
     * This operation deactivates an active coupon, suspending its discount
     * without removing it from the pricing policy.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with deactivated coupon
     */
    Mono<PricingPolicy> deactivateCouponWithPricingPolicy (PricingPolicyId pricingPolicyId, CouponId  couponId);

    /**
     * Redeems the currently applied coupon.
     *
     * This operation increments the redemption count for the applied coupon,
     * tracking usage and enforcing redemption limits.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with redeemed coupon
     */
    Mono<PricingPolicy> redeemCoupon(PricingPolicyId pricingPolicyId);

    // ========== UC6: Apply Cap to VotePrice ==========

    /**
     * Sets a maximum purchase cap for votes.
     *
     * This operation implements UC6: Apply Cap to VotePrice. Sets the
     * maximum number of votes that can be purchased.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param cap the maximum purchase limit
     * @return Mono emitting the pricing policy with applied cap
     */
    Mono<PricingPolicy> setVotePriceCap(PricingPolicyId pricingPolicyId, int cap);

    /**
     * Removes the maximum purchase cap from votes.
     *
     * This operation removes any purchase limit, allowing unlimited
     * vote purchases within the pricing policy.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with cap removed
     */
    Mono<PricingPolicy> removeVotePriceCap(PricingPolicyId pricingPolicyId);

    // ========== Query Operations ==========

    /**
     * Retrieves a pricing policy by its identifier.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy, or empty if not found
     */
    Mono<PricingPolicy> findPricingPolicyById(PricingPolicyId pricingPolicyId);

    /**
     * Retrieves a pricing policy by edition and event identifiers.
     *
     * @param editionId the edition identifier
     * @param eventId the event identifier
     * @return Mono emitting the pricing policy, or empty if not found
     */
    Mono<PricingPolicy> findPricingPolicyByEditionAndEvent(EditionId editionId, EventId eventId);

    /**
     * Retrieves all pricing policies for a specific edition.
     *
     * @param editionId the edition identifier
     * @return Flux emitting all pricing policies for the edition
     */
    Flux<PricingPolicy> findPricingPoliciesByEdition(EditionId editionId);

    /**
     * Retrieves all pricing policies for a specific event.
     *
     * @param eventId the event identifier
     * @return Flux emitting all pricing policies for the event
     */
    Flux<PricingPolicy> findPricingPoliciesByEvent(EventId eventId);

    /**
     * Retrieves all active pricing policies.
     *
     * @return Flux emitting all active pricing policies
     */
    Flux<PricingPolicy> findActivePricingPolicies();

    /**
     * Retrieves all active pricing policies for a specific edition.
     *
     * @param editionId the edition identifier
     * @return Flux emitting all active pricing policies for the edition
     */
    Flux<PricingPolicy> findActivePricingPoliciesByEdition(EditionId editionId);

    /**
     * Retrieves all pricing policies with applied coupons.
     *
     * @return Flux emitting all pricing policies that have coupons applied
     */
    Flux<PricingPolicy> findPricingPoliciesWithCoupons();

    /**
     * Retrieves all pricing policies with a specific coupon code.
     *
     * @param couponCode the coupon code to search for
     * @return Flux emitting all pricing policies with the specified coupon
     */
    Flux<PricingPolicy> findPricingPoliciesByCouponCode(String couponCode);

    /**
     * Retrieves all pricing policies by status.
     *
     * @param status the pricing policy status
     * @return Flux emitting all pricing policies with the specified status
     */
    Flux<PricingPolicy> findPricingPoliciesByStatus(PricingPolicy.Status status);





    // ========== Effective Price Calculation ==========

    /**
     * Calculates the effective vote price for a pricing policy at read time.
     *
     * Fetches the base price from the policy and, if a coupon is applied and
     * active, applies the discount via {@code PromotionApplicationService.calculateDiscount()}.
     * The base price stored on the policy is never mutated by this operation.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the effective price (base price minus any active coupon discount)
     */
    Mono<Money> calculateEffectiveVotePrice(PricingPolicyId pricingPolicyId);

    // ========== Bulk Operations ==========


    /**
     * Applies a coupon to multiple pricing policies in bulk.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @param couponId the coupon to apply
     * @return Flux emitting all pricing policies with applied coupon
     */
    Flux<BatchCouponOperationResult> applyCouponBatch(Flux<PricingPolicyId> pricingPolicyIds, CouponId couponId);

    /**
     * Removes coupons from multiple pricing policies in bulk.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting a result per policy indicating success or failure
     */
    Flux<BatchCouponOperationResult> removeCouponBatch(Flux<PricingPolicyId> pricingPolicyIds);






}
