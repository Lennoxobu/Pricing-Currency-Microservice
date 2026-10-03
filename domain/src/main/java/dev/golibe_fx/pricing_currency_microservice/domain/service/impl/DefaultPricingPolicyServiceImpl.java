package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PricingPolicyException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.VotePriceCapException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests.CouponPolicyOperationResult;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PricingPolicyService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;

import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Default implementation of pricing policy service with comprehensive business logic.

 *
 * @see PricingPolicyService
 * @see PricingPolicy
 */
public class DefaultPricingPolicyServiceImpl implements PricingPolicyService {



    //.............Business Specification fields


    private final CouponValidSpecification couponValidSpec;
    private final VotePriceSpecification votePriceSpec;
    private final CurrencyConversionService currencyConversionService ;
    private final CurrencyAllowedSpecification currencyAllowedSpec;
    private final PromotionApplicationService promotionApplicationService;



    /**
     * Constructs the default pricing policy service implementation.
     *
     * Initializes the service with required repository and business
     * specifications for comprehensive pricing and currency operations.
     *
     * @param couponValidSpec specification for coupon validation logic
     * @param votePriceSpec specification for minimum vote price validation
     */
    public DefaultPricingPolicyServiceImpl(
                                           CouponValidSpecification couponValidSpec,
                                           VotePriceSpecification votePriceSpec,
                                           CurrencyAllowedSpecification currencyAllowedSpec ,
                                           CurrencyConversionService currencyConversionService,
                                           PromotionApplicationService promotionApplicationService) {

        this.couponValidSpec = Objects.requireNonNull(couponValidSpec, "couponValidSpec must not be null");
        this.votePriceSpec = Objects.requireNonNull(votePriceSpec, "minimumVotePriceSpec must not be null");
        this.currencyAllowedSpec = Objects.requireNonNull(currencyAllowedSpec ,  "currencyAllowedSpec must not be null");
        this.currencyConversionService = Objects.requireNonNull(currencyConversionService ,  "currencyService must not be null");
        this.promotionApplicationService = Objects.requireNonNull(promotionApplicationService , "promotionService must not be null");
    }

    // ========== Pricing Policy CRUD Operations Implementation ==========

    @Override
    public PricingPolicy createPricingPolicy(EditionId editionId, EventId eventId, VotePrice votePrice) {
        Objects.requireNonNull(editionId, "editionId must not be null");
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(votePrice, "votePrice must not be null");

        // Validate VotePrice currency is supported
        DomainCurrency votePriceCurrency = votePrice.getPrice().getCurrency();
        if (!currencyAllowedSpec.isSatisfiedBy(votePriceCurrency)) {
            throw new IllegalArgumentException(
                "VotePrice currency '" + votePriceCurrency + "' is not supported. " +
                "Please use one of the allowed currencies: USD, GBP, NGN");
        }

        PricingPolicyId policyId = generateNewPolicyId();

        PricingPolicy newPolicy = PricingPolicy.create(policyId, editionId, eventId, votePrice);

        // Validate business rules using centralised validation
        try {
            validatePricingBusinessRules(newPolicy);
        } catch (DomainException ex) {
            throw new DomainException(ex.getMessage());
        }

        return newPolicy;
    }


    @Override
    public PricingPolicy deletePricingPolicy(PricingPolicy pricePolicy ) {
        Objects.requireNonNull(pricePolicy, "pricing policy must not be null");


            // Check current status and determine appropriate action
            if (pricePolicy.getStatus() != PricingPolicy.Status.DELETED) {
                // Policy already soft-deleted - for compliance and audit reasons,
                // we maintain soft-deleted records. Hard delete would require
                // explicit administrative action and proper authorization.
                // Perform soft delete for active and deactivated policies
                pricePolicy.softDelete();

            }

            return pricePolicy; // Consider soft-deleted as successfully deleted
    }

    // ========== Vote Price Lifecycle Operations Implementation ==========



    @Override
    public PricingPolicy updateVotePriceAmount(PricingPolicy pricePolicy, Money newPriceAmount) {
        Objects.requireNonNull(pricePolicy, "pricePolicy  must not be null");
        Objects.requireNonNull(newPriceAmount, "newPriceAmount must not be null");

        if (!currencyAllowedSpec.isSatisfiedBy(newPriceAmount.getCurrency())) {
            throw new IllegalArgumentException(
                "Currency '" + newPriceAmount.getCurrency() + "' is not supported. " +
                "Please use one of the allowed currencies: USD, GBP, NGN");
        }


        pricePolicy.updateVotePriceAmount(newPriceAmount);

        return pricePolicy;
    }

    @Override
    public PricingPolicy updateVotePriceMinimumQuantity(PricingPolicy pricePolicy, int newMinQty) {
        Objects.requireNonNull(pricePolicy , "pricePolicy  must not be null");

        if (newMinQty <= 0) {
            throw new IllegalArgumentException("Minimum quantity must be positive");
        }


        // Update the minimum quantity using domain method
        pricePolicy.updateVotePriceMinimumQuantity(newMinQty);


        // Validation
        validatePricingBusinessRules(pricePolicy);

        return pricePolicy;
    }

    @Override
    public PricingPolicy updateVotePriceStepQuantity(PricingPolicy pricePolicy , int newStepQty) {
        Objects.requireNonNull(pricePolicy, "PricePolicy  must not be null");

        if (newStepQty <= 0) {
            throw new IllegalArgumentException("Step quantity must be positive");
        }

        // Update the step quantity using domain method
        pricePolicy.updateVotePriceStepQuantity(newStepQty);


        // Validation
        validatePricingBusinessRules(pricePolicy);

        return pricePolicy;
    }

    @Override
    public PricingPolicy setVotePriceCap(PricingPolicy pricePolicy, int newCap) {
        Objects.requireNonNull(pricePolicy , "price policy  must not be null");

        if (newCap <= 0) {
            throw new IllegalArgumentException("Cap must be positive");
        }


        // Set the cap using domain method (includes validation against minimum quantity)
        pricePolicy.setVotePriceCap(newCap);

        // Validation
        validatePricingBusinessRules(pricePolicy);

        return pricePolicy;
    }

    @Override
    public PricingPolicy removeVotePriceCap(PricingPolicy pricePolicy ) {
        Objects.requireNonNull(pricePolicy, "policyId must not be null");


        // Remove the cap using domain method
        pricePolicy.removeVotePriceCap();

        // Validation
        validatePricingBusinessRules(pricePolicy);

        return pricePolicy;
    }



    @Override
    public boolean isValidVoteQuantity(PricingPolicy pricePolicy,  int quantity) {
        Objects.requireNonNull(pricePolicy , "policyId must not be null");

        try {

            // Validate using VotePriceSpecification and quantity-specific business rules
            VotePrice votePrice = pricePolicy.getPrice();

            // First validate the vote price configuration itself
            if (!votePriceSpec.isSatisfiedBy(votePrice)) {
                return false;
            }

            // Then validate the specific quantity against pricing rules
            if (quantity < votePrice.getMinQty()) {
                return false;
            }

            if (quantity % votePrice.getStepQty() != 0) {
                return false;
            }

            return votePrice.getCap().isEmpty() || quantity <= votePrice.getCap().get();
        } catch (IllegalArgumentException e) {
            // Policy not found - return false rather than throwing exception
            return false;
        }
    }


    // ========== Coupon Management Operations Implementation ==========

    @Override
    public PricingPolicy applyCoupon(PricingPolicy pricePolicy , Coupons coupon) {
        Objects.requireNonNull(pricePolicy, "policyId must not be null");
        Objects.requireNonNull(coupon, "coupon must not be null");


        // Redeem coupon
        coupon = promotionApplicationService.redeemCoupon(coupon);

        // Applying Coupon
        pricePolicy.applyCoupon(coupon.getId());

        return pricePolicy;

    }

    @Override
    public PricingPolicy removeCoupon(PricingPolicy pricePolicy , Coupons coupon ) {
        Objects.requireNonNull(pricePolicy , "price policy  must not be null");


       // Unredeeming Coupon
       coupon =  promotionApplicationService.forfeitCoupon(coupon);

       // Removing coupon from pricing policy
       pricePolicy.removeCoupon();

       return pricePolicy;

    }

    @Override
    public CouponPolicyOperationResult activateCoupon(PricingPolicy policy, Coupons currentCoupon ) {
        Objects.requireNonNull(policy, "policyId must not be null");


        // Validate that a coupon is applied
        if (policy.getAppliedCoupon().isEmpty()) {
            throw new IllegalStateException("No coupon applied to activate");
        }

        // Use PromotionApplicationService to activate coupon with proper validation
        Coupons activatedCoupon = promotionApplicationService.activateCoupon(currentCoupon);

        // Apply the activated coupon back to the policy
        policy.applyCoupon(activatedCoupon.getId());

        return new CouponPolicyOperationResult(activatedCoupon, policy);

    }

    @Override
    public CouponPolicyOperationResult deactivateCoupon(PricingPolicy policy , Coupons currentCoupon ) {
        Objects.requireNonNull(policy, "policyId must not be null");


        // Validate that a coupon is applied
        if (policy.getAppliedCoupon().isEmpty()) {
            throw new IllegalStateException("No coupon applied to deactivate");
        }

        // Use PromotionApplicationService to deactivate coupon
        Coupons deactivatedCoupon = promotionApplicationService.deactivateCoupon(currentCoupon);

        // Apply the deactivated coupon back to the policy
        policy.applyCoupon(deactivatedCoupon.getId());

        return new CouponPolicyOperationResult(deactivatedCoupon, policy);

    }


    /**
     * Creates a coupon with percentage discount and applies it to the pricing policy.
     *
     * This method will need to move up to the application layer as Coupons is now an entity not a value object
     * calling both creations methods for the pricing-policy and the coupons to apply this method
     *
     * @param  couponName the coupon name
     * @param  couponCode the coupon code
     * @param policy the pricing policy to apply the coupon to
     * @param percentOff the percentage discount as a percentage value in the range 0-100, such as 12.5 for 12.5%
     * @param startDate the date when the coupon becomes valid
     * @param endDate the date when the coupon expires
     * @param allowedCurrencies list of currencies in which the coupon can be applied
     * @return the pricing policy with the percent-off coupon applied
     */
    @Override
    public PricingPolicy createCouponAndApplyCoupon (PricingPolicy policy,String couponCode , String couponName,  Double percentOff, Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies) {
        Objects.requireNonNull(couponCode, "coupon name must not be null");
        Objects.requireNonNull(couponName, "Coupon code must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        Objects.requireNonNull(percentOff, "percentOff must not be null");
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        Objects.requireNonNull(allowedCurrencies, "allowedCurrencies must not be null");


        // Use PromotionApplicationService to create coupon with comprehensive configuration
        Coupons coupon = promotionApplicationService.createCouponWithConfiguration(
            couponCode,
            couponName,
            CouponPromoType.PERCENTAGE,
            Optional.empty(),
            Optional.of(percentOff),
            Optional.of(startDate),
            Optional.of(endDate),
            Integer.MAX_VALUE,
            allowedCurrencies
        );

        // Apply coupon to policy
        return applyCoupon(policy, coupon);
    }





    // ========== Policy Lifecycle Operations Implementation ==========

    @Override
    public PricingPolicy activatePricingPolicy(PricingPolicy policy ) {
        Objects.requireNonNull(policy, "policy must not be null");


        if (!votePriceSpec.isSatisfiedBy(policy.getPrice())) {
            throw new VotePriceCapException(
                    "Cannot activate policy: vote price configuration violates minimum price requirements.");
        }

        policy.reactivate();

        return policy;
    }

    @Override
    public PricingPolicy deactivatePricingPolicy(PricingPolicy policy) {
        Objects.requireNonNull(policy, "policy must not be null");


        // Deactivate using domain method
        policy.deactivate();

        return policy;
    }


    // Application Layer Method -  As the application owns  persistence

    @Override
    public PricingPolicy recoverPricingPolicy (PricingPolicy policy ) {

        Objects.requireNonNull(policy);

        // Recover using domain method
        policy.recoverDeletedPolicy();

        return policy;

    }



    // For the application layer
    @Override
    public long countPricingPolicies() {
//        repository.countAllPricingPolicies();

        return 0;
    }

    @Override
    public long countActivePricingPolicies() {

//         repository.countActivePricingPolicies();

        return 0;
    }




    // ========== Private Helper Methods ==========

    /**
     * Generates a new unique PricingPolicyId.
     *
     * This method handles the ID generation logic with proper error handling
     * and retry mechanism for high-concurrency scenarios.
     *
     * @return new unique PricingPolicyId
     * @throws IllegalStateException if ID generation fails after retries
     */
    private PricingPolicyId generateNewPolicyId() {
        int maxRetries = 3;
        int attempt = 0;

            try {
                // Generate UUID-based ID - this implementation assumes PricingPolicyId
                // has appropriate constructor or factory method
                // In production, this would use a proper ID generation service
                        PricingPolicyId policyId = new PricingPolicyId(UUID.randomUUID());

                attempt++;
                if (attempt < maxRetries) {
                    // Brief pause before retry to avoid thundering herd
                    Thread.sleep(10);
                }

                return policyId;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("ID generation interrupted", e);
            } catch (Exception e) {

                    throw new IllegalStateException("Failed to generate unique pricing policy ID after " + maxRetries + " attempts", e);
            }

    }










    /**
     * Validates pricing policy business rules using domain specifications.
     *
     * This method centralizes validation logic to ensure consistency across
     * all operations and provides detailed error messages for business rule violations.
     *
     * @param policy the vote price to validate
     * @throws IllegalArgumentException if any business rule is violated
     */
    private void validatePricingBusinessRules(PricingPolicy policy) {
        Objects.requireNonNull(policy, "pricingPolicy must not be null");
        Objects.requireNonNull(policy.getPrice(), "votePrice must not be null");
        Objects.requireNonNull(policy.getStatus(), "pricingPolicy status must not be null");
        Objects.requireNonNull(policy.getCreatedAt(), "createdAt timestamp must not be null");
        Objects.requireNonNull(policy.getUpdatedAt(), "updatedAt timestamp must not be null");


        // Validate Vote Price
        if (!votePriceSpec.isSatisfiedBy(policy.getPrice())) {
            throw new VotePriceCapException(
                    "Vote price configuration violates minimum price requirements. " +
                            "Please ensure the price meets the minimum threshold and currency requirements.");
        }


        // Validate the Policy Status

        if (policy.getStatus() != PricingPolicy.Status.ACTIVE) {
            throw new PricingPolicyException(
                    "Cannot process pricing policy operations on a policy not active. " +
                            "Policy ID: " + policy.getId());
        }

        // Validate policy timestamps

        if (policy.getUpdatedAt().isBefore(policy.getCreatedAt())) {
            throw new DomainException(
                    "Policy updatedAt timestamp cannot be before createdAt timestamp. " +
                            "Policy ID: " + policy.getId());
        }
    }



}
