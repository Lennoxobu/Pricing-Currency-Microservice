package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.mappers;


import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.VotePrice;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Dual mapper for converting between domain aggregate and persistence entities (JPA + R2DBC).
 *
 * - Always use PricingPolicy.rehydrate(...) for safe domain reconstruction.
 * - Prevents accidental event creation during persistence loads.
 */


@Component
public class PricingPolicyMapper {




    // ============================================
    // Domain → JPA Entity
    // ============================================`


    public static  PricingPolicyEntityJpa toEntity(PricingPolicy  domain ) {


        // Check if domain is null
        if (domain == null ) return null;



        PricingPolicyEntityJpa entity =  new PricingPolicyEntityJpa();

        entity.setPricingPolicyId(domain.getId().getId());
        entity.setEditionId(domain.getEditionId().getId());
        entity.setEventId(domain.getEventId().getId());

        VotePrice votePrice = domain.getPrice();
        entity.setVotePriceMinQty(votePrice.getMinQty());
        entity.setVotePriceStepQty(votePrice.getStepQty());
        entity.setVotePriceCapQty(votePrice.getCap().orElse(0));

        entity.setMoneyCurrency(votePrice.getPrice().getCurrency().name());
        entity.setMoneyValue(votePrice.getPrice().getValue().toString());

        entity.setCouponId(domain.getAppliedCoupon().orElse(null).getId());
        entity.setStatus(toEntityStatus(domain.getStatus()));

        entity.setCreatedAt(domain.getCreatedAt());
        entity.setUpdatedAt(domain.getUpdatedAt());

        return entity;
    }

    private static  PricingPolicyEntityJpa.Status toEntityStatus(PricingPolicy.Status status) {
        return PricingPolicyEntityJpa.Status.valueOf(status.name());
    }




    // ============================================
    // JPA Entity → Domain
    // ============================================`


    public static  PricingPolicy toDomain (PricingPolicyEntityJpa entity ) {
        if (entity == null ) return null;

        CurrencyAllowedSpecification currencySpec = new CurrencyAllowedSpecification(List.of(DomainCurrency.values()));
        DomainCurrency currency = DomainCurrency.valueOf(entity.getMoneyCurrency());
        Money money = Money.of(currency, entity.getMoneyValue(), currencySpec);

        VotePrice votePrice = entity.getVotePriceCapQty() != null ?  VotePrice.createWithCap(money, entity.getVotePriceMinQty(), entity.getVotePriceStepQty(), entity.getVotePriceCapQty())
                : VotePrice.create(money , entity.getVotePriceMinQty() ,entity.getVotePriceStepQty());


        return PricingPolicy.rehydrate(
                new PricingPolicyId(entity.getPricingPolicyId()),
                new EditionId(entity.getEditionId()),
                new EventId(entity.getEventId()),
                votePrice,
                Optional.of(new CouponId(entity.getCouponId())),
                toDomainStatus(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static PricingPolicy.Status toDomainStatus(PricingPolicyEntityJpa.Status status) {
        return PricingPolicy.Status.valueOf(status.name());
    }

}
