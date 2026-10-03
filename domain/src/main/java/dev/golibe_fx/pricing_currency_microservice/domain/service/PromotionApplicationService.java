package dev.golibe_fx.pricing_currency_microservice.domain.service;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;

import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * Domain service interface for promotion and coupon application operations.
 *
 * Provides comprehensive coupon lifecycle management, promotion validation,
 * discount calculations, and business rule enforcement for promotional
 * campaigns within the pricing and currency system. This service encapsulates
 * all business rules related to promotional offerings including creation,
 * validation, redemption tracking, and discount calculations.
 *
 * The service supports multiple promotional types, currency-specific validations,
 * usage limits, time-based activations, and provides analytics capabilities
 * for promotional campaign effectiveness.
 */
public interface PromotionApplicationService {

    // ========== Coupon Creation and Management ==========

    /**
     * Creates a new coupon with basic configuration.
     *
     * @param code unique identifier for the coupon
     * @param name display name of the coupon
     * @param type the promotional type of the coupon
     * @param maxUsers maximum number of users who can use this coupon
     * @return the created coupon
     * @throws IllegalArgumentException if parameters are invalid
     */
    Coupons createCoupon(String code, String name, CouponPromoType type, int maxUsers);

    /**
     * Creates a new coupon with comprehensive configuration.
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
     * @return the created coupon
     */
    Coupons createCouponWithConfiguration(String code, String name, CouponPromoType type,
                                         Optional<Money> amountOff, Optional<Double> percentOff,
                                         Optional<Date> startDate, Optional<Date> endDate,
                                         int maxUsers, List<DomainCurrency> allowedCurrencies);

    /**
     * Updates an existing coupon's configuration.
     *
     * @param originalCoupon the original coupon to update
     * @param amountOff new fixed amount discount
     * @param percentOff new percentage discount, such as 12.5 for 12.5%
     * @param startDate new activation start date
     * @param endDate new expiration end date
     * @param allowedCurrencies new list of allowed currencies
     * @return the updated coupon
     */
    Coupons updateCouponConfiguration(Coupons originalCoupon, Money amountOff, Double percentOff,
                                     Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies);

    /**
     * Activates a coupon for use.
     *
     * @param coupon the coupon to activate
     * @return the activated coupon
     */
    Coupons activateCoupon(Coupons coupon);

    /**
     * Deactivates a coupon to prevent further use.
     *
     * @param coupon the coupon to deactivate
     * @return the deactivated coupon
     */
    Coupons deactivateCoupon(Coupons coupon);

    // ========== Coupon Validation Operations ==========

    /**
     * Validates if a coupon can be redeemed.
     *
     * @param coupon the coupon to validate
     * @return true if the coupon is redeemable, false otherwise
     */
     boolean isCouponRedeemable(Coupons coupon);



    /**
     * Comprehensive validation of coupon applicability.
     *
     * @param coupon the coupon to validate
     * @return true if coupon is applicable, false otherwise
     */
    boolean validateCouponApplicability(Coupons coupon);

    // ========== Discount Calculation Operations ==========

    /**
     * Calculates the discount amount for a given coupon and base amount.
     *
     * @param coupon the coupon to apply
     * @param baseAmount the original amount before discount
     * @return the discount amount as Money
     * @throws IllegalArgumentException if calculation is not possible
     */
    Money calculateDiscount(Coupons coupon, Money baseAmount);



//    /**
//     * Calculates the maximum possible discount for a coupon.
//     *
//     * @param coupon the coupon to analyze
//     * @return the maximum discount amount
//     */
//    Money calculateMaximumDiscount(Coupons coupon, Money baseAmount);

    // ========== Coupon Usage Tracking ==========

    /**
     * Records a coupon redemption and updates usage count.
     *
     * @param coupon the coupon being redeemed
     * @return the updated coupon with incremented usage
     * @throws IllegalStateException if coupon cannot be redeemed
     */
    Coupons redeemCoupon(Coupons coupon);


    /**
     * Records a coupon redemption and updates usage count.
     *
     * @param coupon the coupon being redeemed
     * @return the updated coupon with incremented usage
     * @throws IllegalStateException if coupon cannot be redeemed
     */
    Coupons forfeitCoupon (Coupons coupon);

    /**
     * Gets the remaining usage count for a coupon.
     *
     * @param coupon the coupon to check
     * @return the number of remaining uses
     */
    int getRemainingUsageCount(Coupons coupon);

    /**
     * Gets the usage percentage of a coupon.
     *
     * @param coupon the coupon to analyze
     * @return the usage percentage (0.0 to 1.0)
     */
    double getCouponUsagePercentage(Coupons coupon);

    // ========== Analytics and Reporting ==========

    /**
     * Calculates total discount value provided by a coupon.
     *
     * @param coupon the coupon to analyze
     * @return total discount value across all redemptions
     */
    Money calculateTotalDiscountProvided(Coupons coupon);


}