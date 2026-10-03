package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;


import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PromoNotValidException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.*;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Default implementation of promotion and coupon application service.
 *
 * Provides comprehensive implementation for coupon lifecycle management,
 * promotional discount calculations, validation operations, and business
 * rule enforcement. Integrates with domain specifications to ensure
 * proper validation and handles all aspects of promotional campaigns
 * within the pricing and currency microservice architecture.
 *
 *
 */
public class PromotionApplicationServiceImpl implements  PromotionApplicationService {


    //.............Business Specification fields

    private final CouponValidSpecification couponValidSpec;

    /**
     * The infrastructure layer will provide the direct list of currencies that will be passed to the domain
     * This will be a configuration class that will receive the list of acceptable currencies via a .yaml file
     */
    private final CurrencyAllowedSpecification currencyAllowedSpec;
    private final CurrencyConversionService currencyConversionService;
    private static final  MathContext CONTEXT = new MathContext(4 , RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED_PERCENT = BigDecimal.valueOf(100);


    /**
     * Constructs the promotion application service implementation.
     *
     * Initializes the service with required repository, business specifications,
     * and currency conversion service for comprehensive promotion and coupon operations.
     * Ensures null-safety for all dependencies following SOLID principles.
     *
     * @param couponValidSpec specification for coupon validation logic
     * @param currencyConversionService service for currency conversion operations
     * @throws NullPointerException if any parameter is null
     */
    public PromotionApplicationServiceImpl(CouponValidSpecification couponValidSpec,
                                           CurrencyConversionService currencyConversionService,
                                           CurrencyAllowedSpecification currencyAllowedSpec) {


        this.couponValidSpec = Objects.requireNonNull(couponValidSpec, "couponValidSpec must not be null");
        this.currencyConversionService = Objects.requireNonNull(currencyConversionService, "currencyConversionService must not be null");
        this.currencyAllowedSpec =  Objects.requireNonNull(currencyAllowedSpec, " currencySpec must not be null");
    }


    // ========== Coupon Creation and Management Implementation ==========

    @Override
    public Coupons createCoupon(String code, String name, CouponPromoType type, int maxUsers) {
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");


        // Create coupon with default configuration: inactive, no discounts, universal currency support
        var createdCoupon  = Coupons.createNew(
            code.trim(),
            name.trim(),
            type,
            maxUsers
        );

        if (!couponValidSpec.isSatisfiedBy(createdCoupon))
                throw new PromoNotValidException("Invalid coupon");

        return createdCoupon;
    }

    @Override
    public Coupons createCouponWithConfiguration(String code, String name, CouponPromoType type,
                                                Optional<Money> amountOff, Optional<Double> percentOff,
                                                Optional<Date> startDate, Optional<Date> endDate,
                                                int maxUsers, List<DomainCurrency> allowedCurrencies) throws DomainException {
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(amountOff, "amountOff must not be null");
        Objects.requireNonNull(percentOff, "percentOff must not be null");
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        Objects.requireNonNull(allowedCurrencies, "allowedCurrencies must not be null");


        // Validate all currencies are allowed
        for (DomainCurrency currency : allowedCurrencies) {
            if (!currencyAllowedSpec.isSatisfiedBy(currency)) {
                throw new IllegalArgumentException("Currency not allowed: " + currency);
            }
        }

        Coupons coupons = Coupons.createNew(code.trim(), name.trim(),type, maxUsers)
                .withAmountOff(amountOff.orElse(null))
               .withStartDate(startDate.orElse(null))
               .withEndDate(endDate.orElse(null))
               .withPercentOff(percentOff.orElse(null))
               .withAllowedCurrencies(allowedCurrencies);

        if (couponValidSpec.isSatisfiedBy(coupons)) {
            return coupons;
        } else { throw new PromoNotValidException("Coupon not valid " + coupons); }


    }

    @Override
    public Coupons updateCouponConfiguration(Coupons originalCoupon, Money amountOff, Double percentOff,
                                            Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies) {
        Objects.requireNonNull(originalCoupon, "originalCoupon must not be null");
        Objects.requireNonNull(allowedCurrencies, "allowedCurrencies must not be null");


        // Validate all currencies are allowed
        for (DomainCurrency currency : allowedCurrencies) {
            if (!currencyAllowedSpec.isSatisfiedBy(currency)) {
                throw new PromoNotValidException("Currency not allowed: " + currency);
            }
        }

        Coupons updatedCoupon = originalCoupon
            .withAmountOff(amountOff)
            .withPercentOff(percentOff)
            .withStartDate(startDate)
            .withEndDate(endDate)
            .withAllowedCurrencies(allowedCurrencies);


        if (!couponValidSpec.isSatisfiedBy(updatedCoupon))
                throw new PromoNotValidException("Updated Config is not valid please enter valid configurations");

        return updatedCoupon;

    }

    @Override
    public Coupons activateCoupon(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");


        // Use domain specification for validation
        if (!couponValidSpec.isSatisfiedBy(coupon)) {
            throw new IllegalArgumentException("Coupon validation failed");
        }

        return coupon.withActiveStatus(true);
    }

    @Override
    public Coupons deactivateCoupon(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");


        // Idempotent operation - can deactivate regardless of current status
        return coupon.withActiveStatus(false);
    }

    // ========== Coupon Validation Operations Implementation ==========

    @Override
    public boolean isCouponRedeemable(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        // Check if coupon is active
        if (!coupon.isActive()) {
            return false;
        }

        // Use domain specification for comprehensive validation
        return couponValidSpec.isSatisfiedBy(coupon);
    }




    @Override
    public boolean validateCouponApplicability(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");


        // Short-circuit evaluation for performance
        return isCouponRedeemable(coupon) &&
                (coupon.getAmountOff().isPresent() ? currencyAllowedSpec.isSatisfiedBy(coupon.getAmountOff().get().getCurrency()) : true);
    }

    // ========== Discount Calculation Operations Implementation ==========

    @Override
    public Money calculateDiscount(Coupons coupon, Money baseAmount) {
        Objects.requireNonNull(coupon, "coupon must not be null");
        Objects.requireNonNull(baseAmount, "baseAmount must not be null");

        if (baseAmount.getValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("baseAmount must be positive");
        }

        Money discountAmount;

        if (coupon.getAmountOff().isPresent()) {
            // Fixed amount discount
            Money amountOff = coupon.getAmountOff().get();

            // Convert to baseAmount currency if needed
            if (!amountOff.getCurrency().equals(baseAmount.getCurrency())) {
                try {
                    amountOff = currencyConversionService.convertMoney(amountOff, baseAmount.getCurrency());
                } catch (Exception e) {
                    throw new IllegalArgumentException("Failed to convert coupon discount currency: " + e.getMessage(), e);
                }
            }

            discountAmount = Money.of(amountOff.getCurrency(), baseAmount.getValue().subtract(amountOff.getValue() , CONTEXT) , currencyAllowedSpec);
        } else if (coupon.getPercentOff().isPresent()) {
            // Percentage discount
            Double percentOff = coupon.getPercentOff().get();
            // BigDecimal.valueOf is used deliberately: it goes through Double.toString, so 12.5 becomes
            // exactly 12.5 rather than the raw binary expansion new BigDecimal(double) would produce.
            BigDecimal discountValue = baseAmount.getValue()
                    .multiply(BigDecimal.valueOf(percentOff))
                    .divide(ONE_HUNDRED_PERCENT);

            try {
                discountAmount = Money.of(baseAmount.getCurrency(), baseAmount.getValue().subtract(discountValue), currencyAllowedSpec);
            } catch (Exception e) {
                throw new IllegalArgumentException("Failed to create discount money: " + e.getMessage(), e);
            }
        } else {
            // No discount configured
            try {
                return Money.zero(baseAmount.getCurrency(), currencyAllowedSpec);
            } catch (Exception e) {
                throw new IllegalArgumentException("Failed to create zero discount: " + e.getMessage(), e);
            }
        }

        // Ensure discount doesn't exceed base amount
        if (discountAmount.getValue().max(baseAmount.getValue()).equals(discountAmount.getValue()))  return baseAmount;


        return discountAmount;
    }





    // ========== Coupon Usage Tracking Implementation ==========

    @Override
    public Coupons redeemCoupon(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        // Validate coupon is redeemable
        if (!validateCouponApplicability(coupon)) {
            throw new IllegalStateException("Coupon cannot be redeemed");
        }



        // Increment usage count atomically
        int newTimesUsed = coupon.getTimes_used() + 1;

        // Create new coupon instance with incremented usage
        // In a real implementation, publish PromoRedeemEvent here
        // eventPublisher.publish(new PromoRedeemEvent(coupon.getCode(), coupon.getName(), newTimesUsed));

        return coupon.withTimesUsed(newTimesUsed);
    }


    @Override
    public Coupons forfeitCoupon (Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        // Decrement usage count atomically

        int newTimesUsed = coupon.getTimes_used() - 1;

        // Create new coupon instance with incremented usage
        // In a real implementation, publish PromoRedeemEvent here
        // eventPublisher.publish(new PromoRedeemEvent(coupon.getCode(), coupon.getName(), newTimesUsed));


        return coupon.withTimesUsed(newTimesUsed);
    }

    @Override
    public int getRemainingUsageCount(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        int remaining = coupon.getMax_users() - coupon.getTimes_used();
        return Math.max(0, remaining);
    }

    @Override
    public double getCouponUsagePercentage(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        if (coupon.getMax_users() == 0) {
            return 0.0;
        }

        double rawPercentage =  ((double) coupon.getTimes_used() / coupon.getMax_users()) * 100 ;


        return Math.min (rawPercentage ,  100 );

    }

    // ========== Analytics and Reporting Implementation ==========

    @Override
    public Money calculateTotalDiscountProvided(Coupons coupon) {
        Objects.requireNonNull(coupon, "coupon must not be null");

        if (coupon.getAmountOff().isPresent()) {
            // For fixed amount coupons, multiply by times used
            Money amountOff = coupon.getAmountOff().get();

            // Convert to GBP as the base currency for consistent reporting
            if (!amountOff.getCurrency().equals(DomainCurrency.GBP)) {
                try {
                    amountOff = currencyConversionService.convertMoney(amountOff, DomainCurrency.GBP);
                } catch (Exception e) {
                    throw new IllegalArgumentException("Failed to convert coupon amount to base currency: " + e.getMessage(), e);
                }
            }

            BigDecimal totalDiscount = amountOff.getValue().multiply(BigDecimal.valueOf (coupon.getTimes_used()) , CONTEXT);

            try {
                return Money.of(DomainCurrency.GBP, totalDiscount, currencyAllowedSpec);
            } catch (Exception e) {
                throw new IllegalArgumentException("Failed to create total discount: " + e.getMessage(), e);
            }
        } else {
            // For percentage coupons, we need transaction history which is not available
            // Return zero as conservative estimate using base currency
            try {
                return Money.zero(DomainCurrency.GBP, currencyAllowedSpec);
            } catch (Exception e) {
                throw new IllegalArgumentException("Failed to create zero discount: " + e.getMessage(), e);
            }
        }
    }

}
