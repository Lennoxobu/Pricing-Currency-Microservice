package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres;

import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyManagementRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.CouponsJpaRepository;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.PricingPolicyJpaRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Date;




public class PricingPolicyPersistenceAdapter implements PricingPolicyManagementRepositoryOutputPort {

    private final PricingPolicyJpaRepository pricingPolicyRepository;
    private final CouponsJpaRepository couponsRepository;


    public PricingPolicyPersistenceAdapter(PricingPolicyJpaRepository pricingPolicyRepository,
                                           CouponsJpaRepository couponsRepository) {


        this.pricingPolicyRepository = pricingPolicyRepository;
        this.couponsRepository = couponsRepository;
    }

    @Override
    public Mono<PricingPolicy> save(PricingPolicy pricingPolicy) {
        return null;
    }

    @Override
    public Mono<PricingPolicy> findByPolicyId(PricingPolicyId id) {
        return null;
    }

    @Override
    public Flux<PricingPolicy> findAllByEventId(EventId id) {
        return null;
    }

    @Override
    public Flux<PricingPolicy> findAllByEditionId(EditionId id) {
        return null;
    }

    @Override
    public Flux<PricingPolicy> findByStatus(PricingPolicy.Status status) {
        return null;
    }

    @Override
    public Flux<PricingPolicy> findByCreatedBetween(Instant startDate, Instant endDate) {
        return null;
    }

    @Override
    public Flux<PricingPolicy> findAllByCoupon(Coupons coupons) {
        return null;
    }

    @Override
    public Mono<Void> delete(PricingPolicy pricingPolicy) {
        return null;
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
    public Flux<Coupons> findByTypeAndActiveTrue(CouponPromoType couponType) {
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
