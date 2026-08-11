package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres;

import dev.golibe_fx.pricing_currency_microservice.application.out.CouponRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.CouponsJpaRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Date;

/**
 * PostgreSQL persistence adapter for the Coupons entity.
 *
 * Implements the coupon half of persistence; pricing policy persistence is handled
 * by its own adapter so each aggregate has a single owner.
 *
 * @see CouponRepositoryOutputPort
 * @see PricingPolicyPersistenceAdapter
 */
public class CouponPersistenceAdapter implements CouponRepositoryOutputPort {

    private final CouponsJpaRepository couponsRepository;


    public CouponPersistenceAdapter(CouponsJpaRepository couponsRepository) {

        this.couponsRepository = couponsRepository;
    }

    @Override
    public Mono<Coupons> findCouponByCode(String couponCode) {
        return null;
    }

    @Override
    public Mono<Coupons> findCouponById(CouponId couponId) {
        return null;
    }

    @Override
    public Flux<Coupons> findActiveCouponsByType(CouponPromoType couponType) {
        return null;
    }

    @Override
    public Flux<Coupons> findCouponsForCurrency(DomainCurrency domainCurrency) {
        return null;
    }

    @Override
    public Flux<Coupons> findCouponsExpiringWithinDays(int days) {
        return null;
    }

    @Override
    public Flux<Coupons> findCouponsCreatedBetween(Date startDate, Date endDate) {
        return null;
    }

    @Override
    public Flux<Coupons> findAllCoupons() {
        return null;
    }

    @Override
    public Mono<Coupons> save(Coupons coupons) {
        return null;
    }

    @Override
    public Mono<Void> delete(Coupons coupons) {
        return null;
    }
}
