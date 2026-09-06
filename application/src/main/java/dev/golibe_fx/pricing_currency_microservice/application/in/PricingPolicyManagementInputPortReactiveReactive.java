package dev.golibe_fx.pricing_currency_microservice.application.in;

import dev.golibe_fx.pricing_currency_microservice.application.out.CouponRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.out.ExchangeRateRefreshService;
import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyEventPublisher;
import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.out.TimeProvider;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.application.in.result.BatchCouponOperationResult;
import dev.golibe_fx.pricing_currency_microservice.application.usecases.PricingPolicyManagementUsecaseReactive;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.DomainException;
import dev.golibe_fx.pricing_currency_microservice.domain.exception.PricingPolicyException;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests.CouponPolicyOperationResult;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PricingPolicyService;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


/**
 * Reactive Input Port implementing PricingPolicyManagementUsecase.
 * Orchestrates domain service, repository output port, with fully reactive types.
 */


/**
 * Reactive Input Port implementing PricingPolicyManagementUsecase.
 * Orchestrates domain service + repository + event publication.
 * <p>
 * Event Publication Strategy:
 * - Aggregate (PricingPolicy) records domain events during behavior (create, updates, etc.)
 * - We pull uncommitted events AFTER we build the aggregate but BEFORE save (so we keep
 * a stable snapshot of what should be published if persistence succeeds).
 * - After a successful save we publish each event (fire-and-forget via the output port).
 * <p>
 * NOTE:
 * - If you need stronger consistency (e.g. no lost events on publisher failure), implement
 * an Outbox pattern instead of direct publish here.
 */


public class PricingPolicyManagementInputPortReactiveReactive implements PricingPolicyManagementUsecaseReactive {

    private final PricingPolicyRepositoryOutputPort policyRepository;
    private final CouponRepositoryOutputPort couponRepository;
    private final PricingPolicyEventPublisher publisher;
    private final TimeProvider timeProvider;
    private final PricingPolicyService domainService;
    private final PromotionApplicationService promotionApplicationService;
    private final ExchangeRateRefreshService exchangeRateRefreshService;
    private static final Logger log = LoggerFactory.getLogger(PricingPolicyManagementInputPortReactiveReactive.class);


    public PricingPolicyManagementInputPortReactiveReactive(PricingPolicyEventPublisher publisher,
                                                            TimeProvider timeProvider,
                                                            PricingPolicyService domainService,
                                                            PricingPolicyRepositoryOutputPort policyRepository,
                                                            CouponRepositoryOutputPort couponRepository,
                                                            PromotionApplicationService promotionApplicationService,
                                                            ExchangeRateRefreshService exchangeRateRefreshService) {

        this.domainService = domainService;
        this.publisher = publisher;
        this.timeProvider = timeProvider;
        this.policyRepository = policyRepository;
        this.couponRepository = couponRepository;
        this.promotionApplicationService = promotionApplicationService;
        this.exchangeRateRefreshService = exchangeRateRefreshService;
    }


    // ---------------- Create ----------------
    // 1. Let the domain layer create the aggregate (this records PricingPolicyCreatedEvent internally)
    // 2. Pull (and clear) uncommitted events BEFORE persistence, so we have a durable reference.
    //    We only publish them if the save succeeds.
    // 3. Persist, then publish events on success
    // Publish all captured events (if the save actually succeeded and returned a non-null entity)


    /**
     * Creates a new pricing policy for an event edition.
     * <p>
     * This operation implements UC1: Create Price Rule. Creates a new pricing
     * policy with the specified vote price configuration for an event edition.
     *
     * @param editionId the edition identifier
     * @param eventId   the event identifier
     * @param votePrice the vote price configuration
     * @return Mono emitting the created pricing policy
     */
    @Override
    public Mono<PricingPolicy> createPricingPolicy(EditionId editionId, EventId eventId, VotePrice votePrice) throws DomainException {


        PricingPolicy policy = domainService.createPricingPolicy(editionId, eventId, votePrice);

        List<DomainEvent> eventsToPublish = policy.pullUncommittedEvents();

        return policyRepository.save(policy)
                .doOnSuccess(savedPolicy -> eventsToPublish.forEach(publisher::publish));


    }


    /**
     * Creates a new pricing policy with an applied coupon.
     * <p>
     * This operation creates a pricing policy and immediately applies a
     * promotional coupon to it.
     *
     * @param editionId the edition identifier
     * @param eventId   the event identifier
     * @param votePrice the vote price configuration
     * @param coupon    the coupon to apply
     * @return Mono emitting the created pricing policy with applied coupon
     */
    @Override
    public Mono<PricingPolicy> createPricingPolicyWithCoupon(EditionId editionId, EventId eventId, VotePrice votePrice, Coupons coupon) {

        PricingPolicy policy = domainService.createPricingPolicy(editionId, eventId, votePrice);


        List<DomainEvent> eventsToPublish = policy.pullUncommittedEvents();

        if (coupon.getAmountOff().isPresent())
            policy = domainService.applyCoupon(policy, coupon);

        if (coupon.getPercentOff().isPresent())
            policy = domainService.applyCoupon(policy, coupon);


        eventsToPublish.addAll(policy.pullUncommittedEvents());


        return policyRepository.save(policy)
                .doOnSuccess(savedPolicy -> eventsToPublish.forEach(publisher::publish))
                .flatMap(this::withEffectivePrice);


    }

    /**
     * Updates the vote price amount for an existing pricing policy.
     * <p>
     * This operation implements part of UC2: Update Price Rule. Updates only
     * the base price amount while maintaining other pricing configurations.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newPriceAmount  the new vote price amount
     * @return Mono emitting the updated pricing policy
     */
    @Override
    public Mono<PricingPolicy> updateVotePriceAmount(PricingPolicyId pricingPolicyId, Money newPriceAmount) {


        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Update the policy using the domain service
                    foundPolicy = domainService.updateVotePriceAmount(foundPolicy, newPriceAmount);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();


                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to update vote price amount " + error.getMessage());
                });
    }

    /**
     * Updates the minimum quantity requirement for vote purchases.
     * <p>
     * This operation implements part of UC2: Update Price Rule. Updates the
     * minimum number of votes that can be purchased in a single transaction.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newMinQty       the new minimum quantity
     * @return Mono emitting the updated pricing policy
     */
    @Override
    public Mono<PricingPolicy> updateVotePriceMinimumQuantity(PricingPolicyId pricingPolicyId, int newMinQty) {

        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Update the policy using the domain service
                    foundPolicy = domainService.updateVotePriceMinimumQuantity(foundPolicy, newMinQty);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();


                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to update vote price minimum quantity  " + error.getMessage());
                });
    }

    /**
     * Updates the step quantity for vote purchases.
     * <p>
     * This operation implements part of UC2: Update Price Rule. Updates the
     * increment step for vote purchases (e.g., votes can only be purchased
     * in multiples of this step).
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newStepQty      the new step quantity
     * @return Mono emitting the updated pricing policy
     */
    @Override
    public Mono<PricingPolicy> updateVotePriceStepQuantity(PricingPolicyId pricingPolicyId, int newStepQty) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Update the policy using the domain service
                    foundPolicy = domainService.updateVotePriceStepQuantity(foundPolicy, newStepQty);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();


                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to update vote price step quantity  " + error.getMessage());
                });
    }

    /**
     * Updates multiple pricing parameters in a single operation.
     * <p>
     * This operation allows updating price amount, minimum quantity, and
     * step quantity in one atomic operation.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param newPriceAmount  the new vote price amount (optional)
     * @param newMinQty       the new minimum quantity (optional)
     * @param newStepQty      the new step quantity (optional)
     * @return Mono emitting the updated pricing policy
     */
    @Override
    public Mono<PricingPolicy> updateVotePriceConfiguration(PricingPolicyId pricingPolicyId, Money newPriceAmount, Integer newMinQty, Integer newStepQty) {

        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Update all parameters using the domain service
                    if (newPriceAmount != null) {
                        foundPolicy = domainService.updateVotePriceAmount(foundPolicy, newPriceAmount);
                    }
                    if (newMinQty != null) {
                        foundPolicy = domainService.updateVotePriceMinimumQuantity(foundPolicy, newMinQty);
                    }
                    if (newStepQty != null) {
                        foundPolicy = domainService.updateVotePriceStepQuantity(foundPolicy, newStepQty);
                    }

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to update vote price configuration: " + error.getMessage());
                });
    }

    /**
     * Activates a pricing policy, making it available for retrieval.
     * <p>
     * This operation implements UC3: Activate Price Rule. Activates a
     * deactivated pricing policy, making it available for end users.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the activated pricing policy
     */
    @Override
    public Mono<PricingPolicy> activatePricingPolicy(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Activate the policy using the domain service
                    foundPolicy = domainService.activatePricingPolicy(foundPolicy);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to activate pricing policy: " + error.getMessage());
                });
    }

    /**
     * Activates multiple pricing policies in bulk.
     * <p>
     * This operation allows batch activation of pricing policies, useful
     * for event-based or scheduled activations.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting all activated pricing policies
     */
    @Override
    public Flux<PricingPolicy> activatePricingPolicies(Flux<PricingPolicyId> pricingPolicyIds) {
        return pricingPolicyIds
                .flatMap((pricingPolicyId) -> {
                    return activatePricingPolicy(pricingPolicyId)
                            .onErrorMap((error) -> {
                                if (error instanceof PricingPolicyException)
                                    return error;
                                return new DomainException("Pricing policy either cannot be found or activate method was not complete");
                            });
                });
    }

    /**
     * Deactivates a pricing policy, hiding it from retrieval.
     * <p>
     * This operation implements UC4: Deactivate Price Rule. Deactivates an
     * active pricing policy, making it unavailable for end users.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the deactivated pricing policy
     */
    @Override
    public Mono<PricingPolicy> deactivatePricingPolicy(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Deactivate the policy using the domain service
                    foundPolicy = domainService.deactivatePricingPolicy(foundPolicy);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to deactivate pricing policy: " + error.getMessage());
                });
    }

    /**
     * Deactivates multiple pricing policies in bulk.
     * <p>
     * This operation allows batch deactivation of pricing policies, useful
     * for event-based or scheduled deactivations.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting all deactivated pricing policies
     */
    @Override
    public Flux<PricingPolicy> deactivatePricingPolicies(Flux<PricingPolicyId> pricingPolicyIds) {
        return pricingPolicyIds
                .flatMap((pricingPolicyId) -> {
                    return deactivatePricingPolicy(pricingPolicyId)
                            .onErrorMap((error) -> {
                                if (error instanceof PricingPolicyException)
                                    return error;
                                return new DomainException("Pricing policy either cannot be found or activate method was not complete");
                            });
                });
    }

    /**
     * Soft deletes a pricing policy.
     * <p>
     * This operation marks a pricing policy as deleted without physically
     * removing it from the system, preserving audit trail.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the soft-deleted pricing policy
     */
    @Override
    public Mono<PricingPolicy> softDeletePricingPolicy(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Deactivate the policy using the domain service
                    foundPolicy = domainService.deletePricingPolicy(foundPolicy);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to delete pricing policy: " + error.getMessage());
                });
    }


    /**
     * Recover soft deleted pricing policy
     * <p>
     * This operation recovers pricing policy by unmarking the pricing policy and setting the policy to deactivated
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the recovered pricing policy
     */

    @Override
    public Mono<PricingPolicy> recoverPricingPolicy(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .flatMap(foundPolicy -> {

                    //Recover the policy using the domain service
                    foundPolicy = domainService.recoverPricingPolicy(foundPolicy);


                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to recover pricing policy: " + error.getMessage());
                });


    }

    /**
     * Applies a coupon to an existing pricing policy.
     * <p>
     * This operation implements UC5: Apply Promotion to Price Rule. Applies
     * a promotional coupon to modify the effective pricing.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param couponId        the coupon to apply
     * @return Mono emitting the pricing policy with applied coupon
     */
    @Override
    public Mono<PricingPolicy> applyCoupon(PricingPolicyId pricingPolicyId, CouponId couponId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy ->

                        couponRepository.findCouponById(couponId)
                                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                                .flatMap(foundCoupon -> {

                                    // Apply the coupon using the domain service
                                    PricingPolicy updatedPolicy = domainService.applyCoupon(foundPolicy, foundCoupon);

                                    // Store events emitted
                                    List<DomainEvent> eventsToPublish = updatedPolicy.pullUncommittedEvents();

                                    // Save the updated policy in the datastore
                                    return policyRepository.save(updatedPolicy)
                                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                                            .flatMap(this::withEffectivePrice);
                                })
                ).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to apply coupon: " + error.getMessage());
                });
    }

    /**
     * Removes the currently applied coupon from a pricing policy.
     * <p>
     * This operation removes any promotional discount, reverting to the
     * base pricing configuration.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with coupon removed
     */
    @Override
    public Mono<PricingPolicy> removeCoupon(PricingPolicyId pricingPolicyId, CouponId couponId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy ->

                        // Find the correct coupon by ID
                        couponRepository.findCouponById(couponId)
                                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                                .flatMap(coupon -> {

                                    // Remove the coupon using the domain service
                                    PricingPolicy updatedPolicy = domainService.removeCoupon(foundPolicy, coupon);

                                    // Store events emitted
                                    List<DomainEvent> eventsToPublishPolicy = updatedPolicy.pullUncommittedEvents();

                                    // Save the updated policy in the datastore
                                    return policyRepository.save(updatedPolicy)
                                            .doOnSuccess(policy -> eventsToPublishPolicy.forEach(publisher::publish))
                                            .flatMap(this::withEffectivePrice);
                                })
                ).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to remove coupon: " + error.getMessage());
                });
    }

    /**
     * Activates the currently applied coupon.
     * <p>
     * This operation activates a previously applied but inactive coupon,
     * enabling its discount to take effect.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with activated coupon
     */
    @Override
    public Mono<PricingPolicy> activateCouponWithPricingPolicy(PricingPolicyId pricingPolicyId, CouponId couponId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy ->
                        couponRepository.findCouponById(couponId)
                                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                                .flatMap(foundCoupon -> {
                                    // Activate the coupon using the domain service
                                    CouponPolicyOperationResult result = domainService.activateCoupon(foundPolicy, foundCoupon);
                                    List<DomainEvent> pricingPolicyEventsToPublish = result.policy().pullUncommittedEvents();
                                    List<DomainEvent> couponEventsToPublish = result.coupon().pullUncommittedEvents();

                                    return couponRepository.save(result.coupon())
                                            .flatMap(savedCoupon ->
                                                    policyRepository.save(result.policy()))
                                            .doOnSuccess(savedPolicy -> {
                                                couponEventsToPublish.forEach(publisher::publish);
                                                pricingPolicyEventsToPublish.forEach(publisher::publish);
                                            })
                                            .flatMap(this::withEffectivePrice);

                                }).onErrorMap(error -> {
                                    if (error instanceof PricingPolicyException)
                                        return error;

                                    return new DomainException("Failed to remove coupon: " + error.getMessage());
                                }));

    }

    /**
     * Deactivates the currently applied coupon.
     * <p>
     * This operation deactivates an active coupon, suspending its discount
     * without removing it from the pricing policy.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with deactivated coupon
     */
    @Override
    public Mono<PricingPolicy> deactivateCouponWithPricingPolicy(PricingPolicyId pricingPolicyId, CouponId couponId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy ->
                        couponRepository.findCouponById(couponId)
                                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found with ID: " + couponId)))
                                .flatMap(foundCoupon -> {
                                    // Activate the coupon using the domain service
                                    CouponPolicyOperationResult result = domainService.deactivateCoupon(foundPolicy, foundCoupon);
                                    List<DomainEvent> pricingPolicyEventsToPublish = result.policy().pullUncommittedEvents();
                                    List<DomainEvent> couponEventsToPublish = result.coupon().pullUncommittedEvents();

                                    return couponRepository.save(result.coupon())
                                            .flatMap(savedCoupon ->
                                                    policyRepository.save(result.policy()))
                                            .doOnSuccess(savedPolicy -> {
                                                couponEventsToPublish.forEach(publisher::publish);
                                                pricingPolicyEventsToPublish.forEach(publisher::publish);
                                            })
                                            .flatMap(this::withEffectivePrice);

                                }).onErrorMap(error -> {
                                    if (error instanceof PricingPolicyException)
                                        return error;

                                    return new DomainException("Failed to remove coupon: " + error.getMessage());
                                }));
    }

    /**
     * NEED TO CHECK / IMPLEMENT THE DIFFERENCE BETWEEN APPLY COUPON AND REDEEM COUPON
     * Redeems the currently applied coupon.
     * <p>
     * This operation increments the redemption count for the applied coupon,
     * tracking usage and enforcing redemption limits.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with redeemed coupon
     */
    @Override
    public Mono<PricingPolicy> redeemCoupon(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Store events emitted - redeem is typically done via the coupon itself
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to redeem coupon: " + error.getMessage());
                });
    }

    /**
     * Sets a maximum purchase cap for votes.
     * <p>
     * This operation implements UC6: Apply Cap to VotePrice. Sets the
     * maximum number of votes that can be purchased.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @param cap             the maximum purchase limit
     * @return Mono emitting the pricing policy with applied cap
     */
    @Override
    public Mono<PricingPolicy> setVotePriceCap(PricingPolicyId pricingPolicyId, int cap) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Set the cap using the domain service
                    foundPolicy = domainService.setVotePriceCap(foundPolicy, cap);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to set vote price cap: " + error.getMessage());
                });
    }

    /**
     * Removes the maximum purchase cap from votes.
     * <p>
     * This operation removes any purchase limit, allowing unlimited
     * vote purchases within the pricing policy.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy with cap removed
     */
    @Override
    public Mono<PricingPolicy> removeVotePriceCap(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                .flatMap(foundPolicy -> {

                    // Remove the cap using the domain service
                    foundPolicy = domainService.removeVotePriceCap(foundPolicy);

                    // Store events emitted
                    List<DomainEvent> eventsToPublish = foundPolicy.pullUncommittedEvents();

                    // Save the updated policy in the datastore
                    return policyRepository.save(foundPolicy)
                            .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                            .flatMap(this::withEffectivePrice);

                }).onErrorMap(error -> {
                    if (error instanceof PricingPolicyException)
                        return error;

                    return new DomainException("Failed to remove vote price cap: " + error.getMessage());
                });
    }

    /**
     * Retrieves a pricing policy by its identifier.
     *
     * @param pricingPolicyId the pricing policy identifier
     * @return Mono emitting the pricing policy, or empty if not found
     */
    @Override
    public Mono<PricingPolicy> findPricingPolicyById(PricingPolicyId pricingPolicyId) {
        return policyRepository.findByPolicyId(pricingPolicyId)
                .flatMap(this::withEffectivePrice);
    }

    /**
     * Retrieves a pricing policy by edition and event identifiers.
     *
     * @param editionId the edition identifier
     * @param eventId   the event identifier
     * @return Mono emitting the pricing policy, or empty if not found
     */
    @Override
    public Mono<PricingPolicy> findPricingPolicyByEditionAndEvent(EditionId editionId, EventId eventId) {
        return withEffectivePrices(
                policyRepository.findAllByEditionId(editionId)
                        .filter(policy -> policy.getEventId().equals(eventId)))
                .next();
    }

    /**
     * Retrieves all pricing policies for a specific edition.
     *
     * @param editionId the edition identifier
     * @return Flux emitting all pricing policies for the edition
     */
    @Override
    public Flux<PricingPolicy> findPricingPoliciesByEdition(EditionId editionId) {
        return withEffectivePrices(policyRepository.findAllByEditionId(editionId));
    }

    /**
     * Retrieves all pricing policies for a specific event.
     *
     * @param eventId the event identifier
     * @return Flux emitting all pricing policies for the event
     */
    @Override
    public Flux<PricingPolicy> findPricingPoliciesByEvent(EventId eventId) {
        return withEffectivePrices(policyRepository.findAllByEventId(eventId));
    }

    /**
     * Retrieves all active pricing policies.
     *
     * @return Flux emitting all active pricing policies
     */
    @Override
    public Flux<PricingPolicy> findActivePricingPolicies() {
        return withEffectivePrices(policyRepository.findByStatus(PricingPolicy.Status.ACTIVE));
    }

    /**
     * Retrieves all active pricing policies for a specific edition.
     *
     * @param editionId the edition identifier
     * @return Flux emitting all active pricing policies for the edition
     */
    @Override
    public Flux<PricingPolicy> findActivePricingPoliciesByEdition(EditionId editionId) {
        return withEffectivePrices(
                policyRepository.findAllByEditionId(editionId)
                        .filter(policy -> policy.getStatus() == PricingPolicy.Status.ACTIVE));
    }

    /**
     * Retrieves all pricing policies with applied coupons.
     *
     * @return Flux emitting all pricing policies that have coupons applied
     */
    @Override
    public Flux<PricingPolicy> findPricingPoliciesWithCoupons() {
        return withEffectivePrices(
                policyRepository.findByStatus(PricingPolicy.Status.ACTIVE)
                        .filter(policy -> policy.getAppliedCoupon() != null && policy.getAppliedCoupon().isPresent()));
    }

    /**
     * Retrieves all pricing policies with a specific coupon code.
     *
     * @param couponCode the coupon code to search for
     * @return Flux emitting all pricing policies with the specified coupon
     */
    @Override
    public Flux<PricingPolicy> findPricingPoliciesByCouponCode(String couponCode) {
        // Every policy returned here shares the coupon we just fetched, so it is threaded
        // straight through rather than looked up again per policy
        return couponRepository.findCouponByCode(couponCode)
                .flatMapMany(coupon -> exchangeRateRefreshService.ensureFresh()
                        .thenMany(policyRepository.findAllByCoupon(coupon.getId()))
                        .map(policy -> attachDiscount(policy, coupon)));
    }

    /**
     * Retrieves all pricing policies by status.
     *
     * @param status the pricing policy status
     * @return Flux emitting all pricing policies with the specified status
     */
    @Override
    public Flux<PricingPolicy> findPricingPoliciesByStatus(PricingPolicy.Status status) {
        return withEffectivePrices(policyRepository.findByStatus(status));
    }


    // ---------------- Effective price (derived read state) ----------------

    /**
     * Populates the coupon-derived price on a policy before it is handed to a caller.
     * <p>
     * Leaves the policy untouched when no coupon is applied or the applied coupon is
     * inactive — {@code getEffectivePrice()} falls back to the base price, which is the
     * correct answer in both cases. The stored base price is never modified, so a policy
     * that is later saved persists its original amount.
     * <p>
     * Mutates and returns the given instance rather than a copy, matching how the rest of
     * the aggregate behaves. Safe because every load goes through {@code rehydrate}, which
     * yields a fresh object per read; a cache in front of the repository would break that.
     *
     * @param policy the freshly loaded policy to populate
     * @return Mono emitting the same policy, carrying its effective price
     */
    private Mono<PricingPolicy> withEffectivePrice(PricingPolicy policy) {
        if (policy.getAppliedCoupon().isEmpty()) {
            return Mono.just(policy);
        }

        return couponRepository.findCouponById(policy.getAppliedCoupon().get())
                .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found")))
                .flatMap(coupon -> {
                    if (!coupon.isActive()) {
                        return Mono.just(policy);
                    }
                    // The discount may need a currency conversion, so rates must be
                    // current before entering synchronous domain code
                    return exchangeRateRefreshService.ensureFresh()
                            .then(Mono.fromCallable(() -> attachDiscount(policy, coupon)));
                });
    }

    /**
     * Populates the coupon-derived price for a stream of policies.
     * <p>
     * Refreshes exchange rates once for the whole stream rather than per element, and
     * reuses a single lookup per coupon — policies within an edition commonly share one.
     * Streaming is preserved: nothing is buffered while collecting the distinct coupons.
     *
     * @param policies the policies to populate
     * @return Flux emitting the same policies, each carrying its effective price
     */
    private Flux<PricingPolicy> withEffectivePrices(Flux<PricingPolicy> policies) {
        Map<CouponId, Mono<Coupons>> couponLookups = new ConcurrentHashMap<>();

        return exchangeRateRefreshService.ensureFresh()
                .thenMany(policies)
                .flatMap(policy -> {
                    if (policy.getAppliedCoupon().isEmpty()) {
                        return Mono.just(policy);
                    }

                    CouponId couponId = policy.getAppliedCoupon().get();
                    Mono<Coupons> coupon = couponLookups.computeIfAbsent(couponId,
                            id -> couponRepository.findCouponById(id)
                                    .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found: " + id)))
                                    .cache());

                    return coupon.map(found -> attachDiscount(policy, found));
                });
    }

    /**
     * Attaches the discounted price for an active coupon, leaving the policy as-is otherwise.
     * <p>
     * Purely synchronous and assumes rates are already current — every caller refreshes
     * before invoking it, so a stream of policies pays for one refresh rather than one
     * per element.
     *
     * @param policy the policy to populate
     * @param coupon the coupon applied to that policy
     * @return the same policy, carrying its effective price when the coupon is active
     */
    private PricingPolicy attachDiscount(PricingPolicy policy, Coupons coupon) {
        if (coupon.isActive()) {
            policy.attachEffectivePrice(
                    promotionApplicationService.calculateDiscount(coupon, policy.getPrice().getPrice()));
        }
        return policy;
    }

    /**
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @param couponId         the coupon to apply
     * @return Flux emitting all pricing policies with applied coupon
     */
    @Override
    public Flux<BatchCouponOperationResult> applyCouponBatch(Flux<PricingPolicyId> pricingPolicyIds, CouponId couponId) {
        return pricingPolicyIds
                .flatMap(id ->
                        applyCoupon(id, couponId)
                                .map(updatedPolicy -> BatchCouponOperationResult.success(id, updatedPolicy))
                                .onErrorResume(error -> {
                                    log.warn("Failed to apply coupon to pricing policy {}: {}", id, error.getMessage());
                                    return Mono.just(BatchCouponOperationResult.failure(id, error.getMessage()));
                                })
                );
    }

    /**
     * Removes coupons from multiple pricing policies in bulk.
     *
     * @param pricingPolicyIds the collection of pricing policy identifiers
     * @return Flux emitting a result per policy indicating success or failure
     */
    @Override
    public Flux<BatchCouponOperationResult> removeCouponBatch(Flux<PricingPolicyId> pricingPolicyIds) {
        return pricingPolicyIds
                .flatMap(pricingPolicyId ->
                        policyRepository.findByPolicyId(pricingPolicyId)
                                .switchIfEmpty(Mono.error(new PricingPolicyException("Pricing policy not found with ID: " + pricingPolicyId)))
                                .flatMap(foundPolicy -> {
                                    if (foundPolicy.getAppliedCoupon().isEmpty()) {
                                        return Mono.just(BatchCouponOperationResult.success(pricingPolicyId, foundPolicy));
                                    }
                                    return couponRepository.findCouponById(foundPolicy.getAppliedCoupon().get())
                                            .switchIfEmpty(Mono.error(new PricingPolicyException("Coupon not found for policy: " + pricingPolicyId)))
                                            .flatMap(foundCoupon -> {
                                                PricingPolicy updatedPolicy = domainService.removeCoupon(foundPolicy, foundCoupon);
                                                List<DomainEvent> eventsToPublish = updatedPolicy.pullUncommittedEvents();
                                                return policyRepository.save(updatedPolicy)
                                                        .doOnSuccess(policy -> eventsToPublish.forEach(publisher::publish))
                                                        .flatMap(this::withEffectivePrice)
                                                        .map(savedPolicy -> BatchCouponOperationResult.success(pricingPolicyId, savedPolicy));
                                            });
                                })
                                .onErrorResume(error -> {
                                    log.warn("Failed to remove coupon from pricing policy {}: {}", pricingPolicyId, error.getMessage());
                                    return Mono.just(BatchCouponOperationResult.failure(pricingPolicyId, error.getMessage()));
                                })
                );
    }
}
