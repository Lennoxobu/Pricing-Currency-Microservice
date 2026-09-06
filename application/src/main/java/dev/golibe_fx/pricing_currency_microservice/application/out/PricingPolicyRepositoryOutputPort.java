package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Outbound port for persisting and retrieving the PricingPolicy aggregate.
 *
 * Scoped to a single aggregate so that a consumer's dependencies reveal which
 * aggregates it actually touches. Coupon persistence lives in a separate port.
 *
 * @see CouponRepositoryOutputPort
 * @see PricingPolicy
 */
public interface PricingPolicyRepositoryOutputPort {

    // Update & Create methods

    /**
     * Persists a new or modified pricing policy.
     *
     * @param pricingPolicy the aggregate to persist
     * @return Mono emitting the saved pricing policy
     */
    Mono<PricingPolicy> save(PricingPolicy pricingPolicy);


    // Find methods

    /**
     * Finds a pricing policy by its identifier.
     *
     * @param id the pricing policy identifier
     * @return Mono emitting the pricing policy, or empty if not found
     */
    Mono<PricingPolicy> findByPolicyId(PricingPolicyId id);

    /**
     * Finds all pricing policies belonging to an event.
     *
     * @param id the event identifier
     * @return Flux emitting the matching pricing policies
     */
    Flux<PricingPolicy> findAllByEventId(EventId id);

    /**
     * Finds all pricing policies belonging to an edition.
     *
     * @param id the edition identifier
     * @return Flux emitting the matching pricing policies
     */
    Flux<PricingPolicy> findAllByEditionId(EditionId id);

    /**
     * Finds all pricing policies in a given lifecycle status.
     *
     * @param status the pricing policy status
     * @return Flux emitting the matching pricing policies
     */
    Flux<PricingPolicy> findByStatus(PricingPolicy.Status status);

    /**
     * Finds all pricing policies created within a time range.
     *
     * @param startDate start of the range, inclusive
     * @param endDate end of the range, inclusive
     * @return Flux emitting the matching pricing policies
     */
    Flux<PricingPolicy> findByCreatedBetween(Instant startDate, Instant endDate);

    /**
     * Finds all pricing policies that currently have the given coupon applied.
     *
     * Takes a Coupons argument but returns pricing policies, so it belongs to this
     * aggregate's port rather than the coupon one.
     *
     * @param couponId the applied coupon
     * @return Flux emitting the pricing policies referencing that coupon
     */
    Flux<PricingPolicy> findAllByCoupon(CouponId couponId);


    // Delete methods

    /**
     * Removes a pricing policy from the datastore.
     *
     * @param pricingPolicy the aggregate to remove
     * @return Mono completing when the policy is deleted
     */
    Mono<Void> delete(PricingPolicy pricingPolicy);

}
