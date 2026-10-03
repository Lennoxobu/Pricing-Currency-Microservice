package dev.golibe_fx.pricing_currency_microservice.application.usecases;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * Application use case interface for managing promotional coupons.
 *
 * Defines reactive operations for the complete lifecycle of coupons
 * including creation, configuration updates, activation/deactivation,
 * and querying. All operations return reactive types (Mono/Flux) for
 * asynchronous, non-blocking execution.
 *
 * @see Coupons
 */
public interface PromotionManagementUsecaseInputReactive {

    // ========== Coupon Creation ==========

    /**
     * Creates a new coupon with basic configuration.
     *
     * This operation creates a new inactive coupon with the specified
     * promotional type and usage limits.
     *
     * @param code unique identifier for the coupon
     * @param name display name of the coupon
     * @param type the promotional type of the coupon
     * @param maxUsers maximum number of users who can use this coupon
     * @return Mono emitting the created coupon
     */
    Mono<Coupons> createCoupon(String code, String name, CouponPromoType type, int maxUsers);

    /**
     * Creates a new coupon with comprehensive configuration.
     *
     * This operation creates a coupon with full promotional setup including
     * discount values, date ranges, and currency restrictions.
     *
     * @param code unique identifier for the coupon
     * @param name display name of the coupon
     * @param type the promotional type of the coupon
     * @param amountOff optional fixed discount amount
     * @param percentOff optional percentage discount, such as 12.5 for 12.5%
     * @param startDate optional activation start date
     * @param endDate optional expiration end date
     * @param maxUsers maximum number of users who can use this coupon
     * @param allowedCurrencies list of allowed currencies
     * @return Mono emitting the created coupon
     */
    Mono<Coupons> createCouponWithConfiguration(String code, String name, CouponPromoType type,
                                                Optional<Money> amountOff, Optional<Double> percentOff,
                                                Optional<Date> startDate, Optional<Date> endDate,
                                                int maxUsers, List<DomainCurrency> allowedCurrencies);

    // ========== Coupon Updates ==========

    /**
     * Updates an existing coupon's configuration.
     *
     * This operation modifies the discount values, date ranges, and
     * currency restrictions of an existing coupon.
     *
     * @param couponId the coupon identifier
     * @param amountOff new fixed amount discount
     * @param percentOff new percentage discount, such as 12.5 for 12.5%
     * @param startDate new activation start date
     * @param endDate new expiration end date
     * @param allowedCurrencies new list of allowed currencies
     * @return Mono emitting the updated coupon
     */
    Mono<Coupons> updateCouponConfiguration(CouponId couponId, Money amountOff, Double percentOff,
                                            Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies);

    // ========== Coupon Activation ==========

    /**
     * Activates a coupon for use.
     *
     * This operation enables a coupon, allowing it to be applied
     * to pricing policies.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the activated coupon
     */
    Mono<Coupons> activateCoupon(CouponId couponId);


    /**
     * Deactivates a coupon to prevent further use.
     *
     * This operation disables a coupon, preventing it from being
     * applied to pricing policies without removing it.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the deactivated coupon
     */
    Mono<Coupons> deactivateCoupon(CouponId couponId);

    // ========== Coupon Deletion ==========

    /**
     * Deletes a coupon from the system.
     *
     * This operation permanently removes a coupon from the datastore.
     *
     * @param couponId the coupon identifier
     * @return Mono completing when the coupon is deleted
     */
    Mono<Void> deleteCoupon(CouponId couponId);

    // ========== Query Operations ==========

    /**
     * Retrieves a coupon by its identifier.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the coupon, or empty if not found
     */
    Mono<Coupons> findCouponById(CouponId couponId);

    /**
     * Retrieves a coupon by its unique code.
     *
     * @param couponCode the coupon code
     * @return Mono emitting the coupon, or empty if not found
     */
    Mono<Coupons> findCouponByCode(String couponCode);

    /**
     * Retrieves all active coupons by promotional type.
     *
     * @param couponType the promotional type to filter by
     * @return Flux emitting all active coupons of the specified type
     */
    Flux<Coupons> findActiveCouponsByType(CouponPromoType couponType);

    /**
     * Retrieves all coupons valid for a specific currency.
     *
     * @param domainCurrencies  the currency to filter by
     * @return Flux emitting all coupons valid for the specified currency
     */
    Flux<Coupons> findCouponsForCurrencies (Collection<DomainCurrency> domainCurrencies );

    /**
     * Retrieves all coupons in the system.
     *
     * @return Flux emitting all coupons
     */
    Flux<Coupons> findAllCoupons();
}