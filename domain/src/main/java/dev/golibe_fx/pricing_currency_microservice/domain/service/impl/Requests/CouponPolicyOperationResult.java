package dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;

public record CouponPolicyOperationResult(Coupons coupon , PricingPolicy policy) {
}
