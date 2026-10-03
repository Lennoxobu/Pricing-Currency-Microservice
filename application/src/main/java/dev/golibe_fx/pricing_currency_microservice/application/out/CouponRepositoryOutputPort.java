package dev.golibe_fx.pricing_currency_microservice.application.out;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Collection;
import java.util.Date;

/**
 * Outbound port for persisting and retrieving the Coupons entity.
 *
 * Scoped to a single aggregate so that a consumer's dependencies reveal which
 * aggregates it actually touches. Pricing policy persistence lives in a separate port.
 *
 * @see PricingPolicyRepositoryOutputPort
 * @see Coupons
 */
public interface CouponRepositoryOutputPort {

    // Find Coupon Methods

    /**
     * Finds a coupon by its unique code.
     *
     * @param couponCode the coupon code
     * @return Mono emitting the coupon, or empty if not found
     */
    Mono<Coupons> findCouponByCode(String couponCode);

    /**
     * Finds a coupon by its identifier.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the coupon, or empty if not found
     */
    Mono<Coupons> findCouponById(CouponId couponId);

    /**
     * Finds all active coupons of a given promotional type.
     *
     * @param couponType the promotional type to filter by
     * @return Flux emitting the matching active coupons
     */
    Flux<Coupons> findActiveCouponsByType(CouponPromoType couponType);

    /**
     * Finds all coupons valid for a given currency.
     *
     * @param domainCurrency the currency to filter by
     * @return Flux emitting the matching coupons
     */
    Flux<Coupons> findCouponsForCurrencies (Collection<DomainCurrency> domainCurrency);

    /**
     * Finds all coupons expiring within the given number of days.
     *
     * @param days the look-ahead window in days
     * @return Flux emitting the coupons expiring in that window
     */
    Flux<Coupons> findCouponsExpiringWithinDays(int days);

    /**
     * Finds all coupons created within a date range.
     *
     * @param startDate start of the range, inclusive
     * @param endDate end of the range, inclusive
     * @return Flux emitting the matching coupons
     */
    Flux<Coupons> findCouponsCreatedBetween(Instant startDate, Instant endDate);

    /**
     * Retrieves every coupon in the datastore.
     *
     * @return Flux emitting all coupons
     */
    Flux<Coupons> findAllCoupons();


    // Create & Update Method

    /**
     * Persists a new or modified coupon.
     *
     * @param coupons the coupon to persist
     * @return Mono emitting the saved coupon
     */
    Mono<Coupons> save(Coupons coupons);


    // Delete methods

    /**
     * Removes a coupon from the datastore.
     *
     * @param coupons the coupon to remove
     * @return Mono completing when the coupon is deleted
     */
    Mono<Void> delete(Coupons coupons);

}
