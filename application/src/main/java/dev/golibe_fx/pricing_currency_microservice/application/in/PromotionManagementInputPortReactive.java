package dev.golibe_fx.pricing_currency_microservice.application.in;

import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyEventPublisher;
import dev.golibe_fx.pricing_currency_microservice.application.out.CouponRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.usecases.PromotionManagementUsecaseInputReactive;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PricingPolicyException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;


/**
 * Reactive Input Port implementing PromotionManagementUsecaseInputReactive.
 * Orchestrates domain service + repository + event publication for coupon management.
 * <p>
 * Event Publication Strategy:
 * - Entity (Coupons) records domain events during behavior (create, activate, deactivate, etc.)
 * - We pull uncommitted events AFTER we build the entity but BEFORE save (so we keep
 * a stable snapshot of what should be published if persistence succeeds).
 * - After a successful save we publish each event (fire-and-forget via the output port).
 */
public class PromotionManagementInputPortReactive implements PromotionManagementUsecaseInputReactive {

    private final CouponRepositoryOutputPort couponRepository;
    private final PricingPolicyEventPublisher publisher;
    private final PromotionApplicationService promotionService;


    public PromotionManagementInputPortReactive(PricingPolicyEventPublisher publisher,
                                                PromotionApplicationService promotionService,
                                                CouponRepositoryOutputPort couponRepository) {

        this.promotionService = promotionService;
        this.publisher = publisher;
        this.couponRepository = couponRepository;
    }


    // ========== Coupon Creation ==========


    /**
     * Creates a new coupon with basic configuration.
     * <p>
     * This operation creates a new inactive coupon with the specified
     * promotional type and usage limits.
     *
     * @param code     unique identifier for the coupon
     * @param name     display name of the coupon
     * @param type     the promotional type of the coupon
     * @param maxUsers maximum number of users who can use this coupon
     * @return Mono emitting the created coupon
     */
    @Override
    public Mono<Coupons> createCoupon(String code, String name, CouponPromoType type, int maxUsers) {

        Coupons coupon = promotionService.createCoupon(code, name, type, maxUsers);

        List<DomainEvent> eventsToPublish = coupon.pullUncommittedEvents();

        return couponRepository.save(coupon)
                .doOnSuccess(savedCoupon -> eventsToPublish.forEach(publisher::publish));
    }

    /**
     * Creates a new coupon with comprehensive configuration.
     * <p>
     * This operation creates a coupon with full promotional setup including
     * discount values, date ranges, and currency restrictions.
     *
     * @param code              unique identifier for the coupon
     * @param name              display name of the coupon
     * @param type              the promotional type of the coupon
     * @param amountOff         optional fixed discount amount
     * @param percentOff        optional percentage discount, such as 12.5 for 12.5%
     * @param startDate         optional activation start date
     * @param endDate           optional expiration end date
     * @param maxUsers          maximum number of users who can use this coupon
     * @param allowedCurrencies list of allowed currencies
     * @return Mono emitting the created coupon
     */
    @Override
    public Mono<Coupons> createCouponWithConfiguration(String code, String name, CouponPromoType type,
                                                       Optional<Money> amountOff, Optional<Double> percentOff,
                                                       Optional<Date> startDate, Optional<Date> endDate,
                                                       int maxUsers, List<DomainCurrency> allowedCurrencies) {

        Coupons coupon = promotionService.createCouponWithConfiguration(
                code, name, type, amountOff, percentOff, startDate, endDate, maxUsers, allowedCurrencies);

        List<DomainEvent> eventsToPublish = coupon.pullUncommittedEvents();

        return couponRepository.save(coupon)
                .doOnSuccess(savedCoupon -> eventsToPublish.forEach(publisher::publish));
    }


    // ========== Coupon Updates ==========


    /**
     * Updates an existing coupon's configuration.
     * <p>
     * This operation modifies the discount values, date ranges, and
     * currency restrictions of an existing coupon.
     *
     * @param couponId          the coupon identifier
     * @param amountOff         new fixed amount discount
     * @param percentOff        new percentage discount, such as 12.5 for 12.5%
     * @param startDate         new activation start date
     * @param endDate           new expiration end date
     * @param allowedCurrencies new list of allowed currencies
     * @return Mono emitting the updated coupon
     */
    @Override
    public Mono<Coupons> updateCouponConfiguration(CouponId couponId, Money amountOff, Double percentOff,
                                                   Date startDate, Date endDate, List<DomainCurrency> allowedCurrencies) {
        return couponRepository.findCouponById(couponId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                .flatMap(foundCoupon -> {

                    // Update the coupon using the domain service
                    Coupons updatedCoupon = promotionService.updateCouponConfiguration(
                            foundCoupon, amountOff, percentOff, startDate, endDate, allowedCurrencies);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = updatedCoupon.pullUncommittedEvents();

                    // Save the updated coupon in the datastore
                    return couponRepository.save(updatedCoupon)
                            .doOnSuccess(savedCoupon -> eventsToPublish.forEach(publisher::publish));

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to update coupon configuration: " + error.getMessage());
                });
    }


    // ========== Coupon Activation ==========


    /**
     * Activates a coupon for use.
     * <p>
     * This operation enables a coupon, allowing it to be applied
     * to pricing policies.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the activated coupon
     */
    @Override
    public Mono<Coupons> activateCoupon(CouponId couponId) {
        return couponRepository.findCouponById(couponId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                .flatMap(foundCoupon -> {

                    // Activate the coupon using the domain service
                    Coupons activatedCoupon = promotionService.activateCoupon(foundCoupon);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = activatedCoupon.pullUncommittedEvents();

                    // Save the updated coupon in the datastore
                    return couponRepository.save(activatedCoupon)
                            .doOnSuccess(savedCoupon -> eventsToPublish.forEach(publisher::publish));

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to activate coupon: " + error.getMessage());
                });
    }


    /**
     * Deactivates a coupon to prevent further use.
     * <p>
     * This operation disables a coupon, preventing it from being
     * applied to pricing policies without removing it.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the deactivated coupon
     */
    @Override
    public Mono<Coupons> deactivateCoupon(CouponId couponId) {
        return couponRepository.findCouponById(couponId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                .flatMap(foundCoupon -> {

                    // Deactivate the coupon using the domain service
                    Coupons deactivatedCoupon = promotionService.deactivateCoupon(foundCoupon);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = deactivatedCoupon.pullUncommittedEvents();

                    // Save the updated coupon in the datastore
                    return couponRepository.save(deactivatedCoupon)
                            .doOnSuccess(savedCoupon -> eventsToPublish.forEach(publisher::publish));

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to deactivate coupon: " + error.getMessage());
                });
    }


    // ========== Coupon Deletion ==========


    /**
     * Deletes a coupon from the system.
     * <p>
     * This operation permanently removes a coupon from the datastore.
     *
     * @param couponId the coupon identifier
     * @return Mono completing when the coupon is deleted
     */
    @Override
    public Mono<Void> deleteCoupon(CouponId couponId) {
        return couponRepository.findCouponById(couponId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                .flatMap(couponRepository::delete)
                .onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to delete coupon: " + error.getMessage());
                });
    }


    // ========== Query Operations ==========


    /**
     * Retrieves a coupon by its identifier.
     *
     * @param couponId the coupon identifier
     * @return Mono emitting the coupon, or empty if not found
     */
    @Override
    public Mono<Coupons> findCouponById(CouponId couponId) {
        return couponRepository.findCouponById(couponId);
    }

    /**
     * Retrieves a coupon by its unique code.
     *
     * @param couponCode the coupon code
     * @return Mono emitting the coupon, or empty if not found
     */
    @Override
    public Mono<Coupons> findCouponByCode(String couponCode) {
        return couponRepository.findCouponByCode(couponCode);
    }

    /**
     * Retrieves all active coupons by promotional type.
     *
     * @param couponType the promotional type to filter by
     * @return Flux emitting all active coupons of the specified type
     */
    @Override
    public Flux<Coupons> findActiveCouponsByType(CouponPromoType couponType) {
        return couponRepository.findActiveCouponsByType(couponType);
    }

    /**
     * Retrieves all coupons valid for a specific currency.
     *
     * @param domainCurrencies the currency to filter by
     * @return Flux emitting all coupons valid for the specified currency
     */
    @Override
    public Flux<Coupons> findCouponsForCurrencies(Collection<DomainCurrency> domainCurrencies) {
        return couponRepository.findCouponsForCurrencies(domainCurrencies);
    }

    /**
     * Retrieves all coupons in the system.
     *
     * @return Flux emitting all coupons
     */
    @Override
    public Flux<Coupons> findAllCoupons() {
        return couponRepository.findAllCoupons();
    }
}