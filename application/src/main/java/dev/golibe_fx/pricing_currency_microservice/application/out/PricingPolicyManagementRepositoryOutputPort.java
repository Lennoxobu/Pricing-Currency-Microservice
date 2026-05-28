package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

public interface PricingPolicyManagementRepositoryOutputPort {




    // ========= PricingPolicy ======== //

    // Update & Create methods
    Mono<PricingPolicy> save (PricingPolicy pricingPolicy);



    // Find methods

    Mono<PricingPolicy> findByPolicyId (PricingPolicyId id );
    Flux<PricingPolicy> findAllByEventId (EventId id);
    Flux<PricingPolicy> findAllByEditionId (EditionId id );
    Flux<PricingPolicy> findByStatus(PricingPolicy.Status status);
    Flux<PricingPolicy> findByCreatedBetween(Instant startDate, Instant endDate);
    Flux <PricingPolicy> findAllByCoupon(Coupons coupons);



    // Delete methods

    Mono<Void> delete (PricingPolicy pricingPolicy);





    // ======== Promotions  =========== //


    // Find Coupon Methods

    Mono<Coupons> findCouponByCode(String couponCode);
    Mono<Coupons> findCouponById (CouponId couponId);
    Flux<Coupons> findActiveCouponsByType(dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType couponType);
    Flux<Coupons> findCouponsForCurrency(DomainCurrency domainCurrency);
    Flux<Coupons> findCouponsExpiringWithinDays(int days);
    Flux<Coupons> findCouponsCreatedBetween(java.util.Date startDate, java.util.Date endDate);
    Flux<Coupons> findAllCoupons();
    Flux<Coupons> findByTypeAndActiveTrue(dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType couponType);

    // Create & Update Method
    Mono<Coupons> save (Coupons coupons);


    // Delete methods
    Mono<Void> delete (Coupons coupons);

}
