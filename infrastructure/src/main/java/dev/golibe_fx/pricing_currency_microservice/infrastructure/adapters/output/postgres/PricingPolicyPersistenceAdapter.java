package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres;

import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.mappers.PricingPolicyMapper;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.PricingPolicyJpaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;

import java.util.Date;
import java.util.function.Supplier;

/**
 * PostgreSQL persistence adapter for the PricingPolicy aggregate.
 *
 * Implements the pricing policy half of persistence; coupon persistence is handled
 * by its own adapter so each aggregate has a single owner.
 *
 * @see PricingPolicyRepositoryOutputPort
 * @see CouponPersistenceAdapter
 */


@Component
public class PricingPolicyPersistenceAdapter implements PricingPolicyRepositoryOutputPort {

    private final PricingPolicyJpaRepository pricingPolicyRepository;
    private final TransactionTemplate txTemplate;


    public PricingPolicyPersistenceAdapter(PricingPolicyJpaRepository pricingPolicyRepository,
                                           TransactionTemplate txTemplate) {

        this.pricingPolicyRepository = pricingPolicyRepository;
        this.txTemplate = txTemplate;
    }

    @Override
    public Mono<PricingPolicy> save(PricingPolicy domain) {
        return Mono.fromCallable(() ->
                     txTemplate.execute((transactionStatus ) -> pricingPolicyRepository.save(PricingPolicyMapper.toEntity(domain)))
               )

                .subscribeOn(Schedulers.boundedElastic())
                .onErrorMap(DataIntegrityViolationException.class , error -> new DuplicateKeyException("PricingPolicy uniqueness violation: " + error.getMessage(), error) )
                .flatMap(jpaEntity -> {

                    if (jpaEntity == null ) {
                        return Mono.error(new IllegalStateException("Transaction returned null entity when saving PricingPolicy " + domain.getId()));
                    }


                    return Mono.just(PricingPolicyMapper.toDomain(jpaEntity));
                });
    }

    @Override
    public Mono<PricingPolicy> findByPolicyId(PricingPolicyId id) {
        return blocking(() -> pricingPolicyRepository.findById(id.getId())
                .map (PricingPolicyMapper::toDomain)
                .orElse(null))
                .flatMap(Mono::justOrEmpty);

    }

    @Override
    public Flux<PricingPolicy> findAllByEventId(EventId id) {
        return blocking (() -> pricingPolicyRepository.findAllByEventId(id.getId()))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map(PricingPolicyMapper:: toDomain));
    }

    @Override
    public Flux<PricingPolicy> findAllByEditionId(EditionId id) {
        return blocking (() -> pricingPolicyRepository.findAllEditionId(id.getId()))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map(PricingPolicyMapper:: toDomain));
    }

    @Override
    public Flux<PricingPolicy> findByStatus(PricingPolicy.Status status) {
        return blocking (() -> pricingPolicyRepository.findAllByStatus(PricingPolicyEntityJpa.Status.valueOf(status.name())))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                            .map( PricingPolicyMapper::toDomain ));
    }

    @Override
    public Flux<PricingPolicy> findByCreatedBetween(Instant startDate, Instant endDate) {
        return blocking (() -> pricingPolicyRepository.findAllActiveCreatedBetween(Date.from(startDate) , Date.from(endDate)))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( PricingPolicyMapper::toDomain ));
    }

    @Override
    public Flux<PricingPolicy> findAllByCoupon(CouponId couponId) {
        return blocking(() -> pricingPolicyRepository.findAllByCouponId(couponId.getId()))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( PricingPolicyMapper::toDomain ));
    }

    @Override
    public Mono<Void> delete(PricingPolicy domain) {
        return Mono.fromRunnable(() ->
            pricingPolicyRepository.delete(PricingPolicyMapper.toEntity(domain))
        )
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }


    private <T> Mono<T> blocking(Supplier<T> supplier) {
        return Mono.fromSupplier(supplier)
                .subscribeOn(Schedulers.boundedElastic());
    }


}
