package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres;

import dev.golibe_fx.pricing_currency_microservice.application.out.CouponRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.CouponsEntityJpa;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.mappers.CouponsMapper;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository.CouponsJpaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.function.Supplier;

/**
 * PostgreSQL persistence adapter for the Coupons entity.
 *
 * Implements the coupon half of persistence; pricing policy persistence is handled
 * by its own adapter so each aggregate has a single owner.
 *
 * @see CouponRepositoryOutputPort
 * @see PricingPolicyPersistenceAdapter
 */


@Component
public class CouponPersistenceAdapter implements CouponRepositoryOutputPort {

    private final CouponsJpaRepository couponsRepository;
    private final TransactionTemplate txTemplate;



    public CouponPersistenceAdapter(CouponsJpaRepository couponsRepository,
                                    TransactionTemplate txTemplate) {

        this.couponsRepository = couponsRepository;
        this.txTemplate = txTemplate;
    }

    @Override
    public Mono<Coupons> findCouponByCode(String couponCode) {
        return blocking(() -> couponsRepository.findByCode(couponCode)
                .map(CouponsMapper::toDomain)
                .orElse(null))
                .flatMap(Mono::justOrEmpty);
    }

    @Override
    public Mono<Coupons> findCouponById(CouponId couponId) {
        return blocking(() -> couponsRepository.findById(couponId.getId())
                .map (CouponsMapper::toDomain)
                .orElse(null))
                .flatMap(Mono::justOrEmpty);
    }

    @Override
    public Flux<Coupons> findActiveCouponsByType(CouponPromoType couponType) {
        return blocking (() -> couponsRepository.findAllByType(CouponsEntityJpa.CouponPromoType.valueOf(couponType.name())))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( CouponsMapper::toDomain ));
    }

    @Override
    public Flux<Coupons> findCouponsForCurrencies (Collection<DomainCurrency> domainCurrencies ) {
        return blocking (() -> couponsRepository.findAllByAllowedCurrencyIn(domainCurrencies.stream()
                .map(domainCurrency ->  CouponsEntityJpa.DomainCurrency.valueOf(domainCurrency.name()))
                .toList()))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( CouponsMapper::toDomain ));
    }

    @Override
    public Flux<Coupons> findCouponsExpiringWithinDays(int days) {
        return blocking (() -> couponsRepository.findAllExpiringBetween(Date.from(Instant.now()) , Date.from(Instant.now().plus(Duration.ofDays(days)))))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( CouponsMapper::toDomain ));
    }

    @Override
    public Flux<Coupons> findCouponsCreatedBetween(Instant startDate, Instant endDate) {
        return blocking (() -> couponsRepository.findAllCreatedBetween(Date.from(startDate) , Date.from(endDate)))
                .flatMapMany(entityList -> Flux.fromIterable(entityList)
                        .map( CouponsMapper::toDomain ));
    }


    // Going to leave this until  i have a reason to implement this

    @Override
    public Flux<Coupons> findAllCoupons() {
        return null;
    }

    @Override
    public Mono<Coupons> save(Coupons domain) {
           return Mono.defer(() ->
                        Mono.fromCallable(() ->
                                txTemplate.execute(status ->
                                        couponsRepository.save(CouponsMapper.toJpaEntity(domain))
                                )
                        )
                )
                .subscribeOn(Schedulers.boundedElastic())

                // Translate specific unique / integrity failures first
                .onErrorMap(DataIntegrityViolationException.class,
                        ex -> new DuplicateKeyException("UserProfile uniqueness violation: " + ex.getMessage(), ex))

                // Continue the normal happy path mapping
                .flatMap(savedEntity -> {
                    if (savedEntity == null) {
                        return Mono.error(new IllegalStateException(
                                "Transaction returned null entity when saving UserProfile " + domain.getId()));
                    }
                    return Mono.just(CouponsMapper.toDomain(savedEntity));
                })

                // (Optional) further refinement for other low-level exceptions can go here
                ;
    }

    @Override
    public Mono<Void> delete(Coupons domain ) {
        return Mono.fromRunnable(() ->
                        couponsRepository.delete(CouponsMapper.toJpaEntity(domain))
                )
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }


    private <T> Mono<T> blocking(Supplier<T> supplier) {
        return Mono.fromSupplier(supplier)
                .subscribeOn(Schedulers.boundedElastic());
    }
}
