package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.mappers;


import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.CouponsEntityJpa;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Dual mapper for converting between domain aggregate and persistence entities (JPA + R2DBC).
 *
 * - Always use Coupons.rehydrate(...) for safe domain reconstruction.
 * - Prevents accidental event creation during persistence loads.
 */



@Component
public class CouponsMapper {


    // ============================================
    // Domain → JPA Entity
    // ============================================`


    public static CouponsEntityJpa toJpaEntity (Coupons  domain ) {

        // Check if domain is null
        if (domain == null ) return null;

        CouponsEntityJpa entity = new CouponsEntityJpa();

        entity.setCouponId(domain.getId().getId());
        entity.setName(domain.getName());
        entity.setCode(domain.getCode());
        entity.setType(CouponsEntityJpa.CouponPromoType.valueOf(domain.getType().name()));

        entity.setAmountOff(domain.getAmountOff().map(amountOff -> amountOff.getValue().doubleValue()));
        entity.setAmountOffCurrency(domain.getAmountOff().map(amountOff -> amountOff.getCurrency().name()));

        entity.setPercentOff(domain.getPercentOff().map(Long::doubleValue));

        entity.setStartDate(domain.getStart_date());
        entity.setEndDate(domain.getEnd_date());

        entity.setMaxUsers(domain.getMax_users());

        entity.setCurrenciesAllowed(domain.getCurrencies_allowed() == null ? null
                : domain.getCurrencies_allowed().stream()
                        .map(currency -> CouponsEntityJpa.DomainCurrency.valueOf(currency.name()))
                        .toList());

        entity.setActive(domain.isActive());

        entity.setCreatedAt(domain.getCreatedAt());
        entity.setUpdatedAt(domain.getUpdatedAt());

        return entity;
    }




    // ============================================
    // JPA Entity →  Domain
    // ============================================`



    public static  Coupons toDomain  (CouponsEntityJpa entity ) {

        // Check if entity is null
        if (entity == null ) return null;

        CurrencyAllowedSpecification currencySpec = new CurrencyAllowedSpecification(List.of(DomainCurrency.values()));

        CouponPromoType type = CouponPromoType.valueOf(entity.getType().name());

        Optional<Money> amountOff = entity.getAmountOff().flatMap(value ->
                entity.getAmountOffCurrency().map(currency ->
                        Money.of(DomainCurrency.valueOf(currency), BigDecimal.valueOf(value), currencySpec)));

        Optional<Long> percentOff = entity.getPercentOff().map(Double::longValue);

        List<DomainCurrency> currenciesAllowed = entity.getCurrenciesAllowed() == null ? null
                : entity.getCurrenciesAllowed().stream()
                        .map(currency -> DomainCurrency.valueOf(currency.name()))
                        .toList();

        return Coupons.rehydrate(
                new CouponId(entity.getCouponId()),
                entity.getCode(),
                entity.getName(),
                type,
                amountOff,
                percentOff,
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getMaxUsers(),
                entity.getTimesUsed(),
                currenciesAllowed,
                entity.isActive(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }



}
