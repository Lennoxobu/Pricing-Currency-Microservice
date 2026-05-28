package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests.CouponPolicyOperationResult;

public class CouponPolicyConsistencySpecification extends  BaseSpecification<CouponPolicyOperationResult> {
    /**
     * Implement this to define your specific domain rule.
     *
     * @param candidate the object to evaluate
     * @return true if the specification is satisfied, false otherwise
     */
    @Override
    public boolean isSatisfiedBy(CouponPolicyOperationResult candidate) {
        return candidate.coupon().getId().equals(candidate.policy().getAppliedCoupon());
    }
}
