package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.mappers;

import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EditionId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.EventId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.PricingPolicyId;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.VotePrice;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the non-persistence of PricingPolicy's derived effective price.
 *
 * The effective price is populated in memory at read time and must never reach the
 * datastore: persisting it would overwrite the base price column, and the next read
 * would then apply the coupon discount a second time.
 *
 * @see PricingPolicy#attachEffectivePrice
 * @see PricingPolicyMapper
 */
@DisplayName("PricingPolicyMapper effective price handling")
class PricingPolicyMapperEffectivePriceTest {

    private static final long BASE_AMOUNT = 1000L;
    private static final long DISCOUNTED_AMOUNT = 750L;

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));

    private final PricingPolicyMapper mapper = new PricingPolicyMapper();

    private PricingPolicy policyWithBasePrice() {
        Money basePrice = Money.of(DomainCurrency.GBP, BASE_AMOUNT, currencyAllowedSpec);
        VotePrice votePrice = VotePrice.create(basePrice, 5, 1);

        return PricingPolicy.create(
                new PricingPolicyId(UUID.randomUUID()),
                new EditionId(UUID.randomUUID()),
                new EventId(UUID.randomUUID()),
                votePrice);
    }

    @Test
    @DisplayName("Should persist the base price even when an effective price is attached")
    void shouldPersistBasePriceEvenWhenEffectivePriceIsAttached() {
        PricingPolicy policy = policyWithBasePrice();
        policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, DISCOUNTED_AMOUNT, currencyAllowedSpec));

        PricingPolicyEntityJpa entity = mapper.toEntity(policy);

        assertEquals(0, new BigDecimal(entity.getMoneyValue()).compareTo(BigDecimal.valueOf(BASE_AMOUNT)),
                "the discounted price must never reach the money column");
        assertEquals(DomainCurrency.GBP.name(), entity.getMoneyCurrency());
    }

    @Test
    @DisplayName("Should not carry an effective price back when mapping an entity to the domain")
    void shouldNotCarryEffectivePriceBackWhenMappingToDomain() {
        PricingPolicy policy = policyWithBasePrice();
        policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, DISCOUNTED_AMOUNT, currencyAllowedSpec));

        PricingPolicy roundTripped = mapper.toDomain(mapper.toEntity(policy));

        // A rehydrated policy starts with no effective price, so getEffectivePrice()
        // falls back to base until the application populates it again
        assertEquals(0, roundTripped.getEffectivePrice().getValue().compareTo(BigDecimal.valueOf(BASE_AMOUNT)));
        assertEquals(0, roundTripped.getPrice().getPrice().getValue().compareTo(BigDecimal.valueOf(BASE_AMOUNT)));
    }

    @Test
    @DisplayName("Should keep the base price stable across repeated save and load cycles")
    void shouldKeepBasePriceStableAcrossRepeatedSaveAndLoadCycles() {
        PricingPolicy policy = policyWithBasePrice();

        // Simulates read -> attach discount -> save -> read again, which is where a
        // persisted derived price would compound the discount on every cycle
        for (int cycle = 0; cycle < 3; cycle++) {
            policy.attachEffectivePrice(Money.of(DomainCurrency.GBP, DISCOUNTED_AMOUNT, currencyAllowedSpec));
            policy = mapper.toDomain(mapper.toEntity(policy));
        }

        assertEquals(0, policy.getPrice().getPrice().getValue().compareTo(BigDecimal.valueOf(BASE_AMOUNT)));
        assertEquals(0, policy.getEffectivePrice().getValue().compareTo(BigDecimal.valueOf(BASE_AMOUNT)));
    }
}
