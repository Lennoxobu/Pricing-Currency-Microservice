package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;

import java.util.List;

/**
 * Specification to validate if a currency is allowed for pricing operations.
 *
 * Checks business rules around supported currencies for the pricing system.
 */
public class CurrencyAllowedSpecification extends BaseSpecification<DomainCurrency> {

    private final List<DomainCurrency> allowedCurrencies;

    /**
     * Creates a specification with a list of allowed currencies.
     *
     * @param allowedCurrencies list of currencies that are permitted
     */
    public CurrencyAllowedSpecification(List<DomainCurrency> allowedCurrencies) {
        this.allowedCurrencies = allowedCurrencies != null ? allowedCurrencies : List.of();
    }

    @Override
    public boolean isSatisfiedBy(DomainCurrency candidate) {
        //Filter for null -> null checker

        if (candidate == null) {
            return false;
        }

        if (allowedCurrencies.contains(candidate)) {
            return true;
        } else { return false; }

    }
}
