package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres;

import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.PricingPolicyJpaRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * PostgreSQL persistence adapter for the PricingPolicy aggregate.
 *
 * Implements the pricing policy half of persistence; coupon persistence is handled
 * by its own adapter so each aggregate has a single owner.
 *
 * @see PricingPolicyRepositoryOutputPort
 * @see CouponPersistenceAdapter
 */
public class PricingPolicyPersistenceAdapter implements PricingPolicyRepositoryOutputPort {

    private final PricingPolicyJpaRepository pricingPolicyRepository;


    public PricingPolicyPersistenceAdapter(PricingPolicyJpaRepository pricingPolicyRepository ) {

        this.pricingPolicyRepository = pricingPolicyRepository;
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
}
