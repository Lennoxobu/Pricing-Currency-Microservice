package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.VotePrice;

/**
 * Specification to validate if vote price meets minimum constraints.
 *
 * Checks business rules around minimum quantity and pricing requirements.
 */
public class VotePriceSpecification extends BaseSpecification<VotePrice> {


    @Override
    public boolean isSatisfiedBy(VotePrice candidate) {


        // Check if minimum quantity is lower than step quantity
        if (candidate.getMinQty() < candidate.getStepQty()) {
            return false;
        }

        // Check if stepQty + minQty is greater than cap when cap is present
        if (candidate.getCap().isPresent()) {
            if (candidate.getCap().get() % candidate.getStepQty() != 0) {
                return false;
            }

            int combinedQuantity = candidate.getStepQty() + candidate.getMinQty();
            if (combinedQuantity > candidate.getCap().get()) {
                return false;
            }
        }

        return true;
    }
}
