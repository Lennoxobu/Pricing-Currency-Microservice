package dev.golibe_fx.pricing_currency_microservice.application.in.result;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;

/**
 * Result type for batch coupon operations (apply or remove).
 *
 * Carries the outcome of a single policy operation within a batch,
 * allowing callers to identify which policies succeeded and which failed
 * without terminating the entire batch on a partial failure.
 *
 * @param policyId     the identifier of the pricing policy this result belongs to
 * @param policy       the updated pricing policy on success; null on failure
 * @param errorMessage description of the failure; null on success
 * @param success      true if the operation completed successfully
 */
public record BatchCouponOperationResult(
        PricingPolicyId policyId,
        PricingPolicy policy,
        String errorMessage,
        boolean success) {

    /**
     * Creates a successful batch coupon operation result.
     *
     * @param policyId the identifier of the successfully updated pricing policy
     * @param policy   the updated pricing policy
     * @return a successful BatchCouponOperationResult
     */
    public static BatchCouponOperationResult success(PricingPolicyId policyId, PricingPolicy policy) {
        return new BatchCouponOperationResult(policyId, policy, null, true);
    }

    /**
     * Creates a failed batch coupon operation result.
     *
     * @param policyId     the identifier of the pricing policy that failed
     * @param errorMessage description of why the operation failed
     * @return a failed BatchCouponOperationResult
     */
    public static BatchCouponOperationResult failure(PricingPolicyId policyId, String errorMessage) {
        return new BatchCouponOperationResult(policyId, null, errorMessage, false);
    }
}