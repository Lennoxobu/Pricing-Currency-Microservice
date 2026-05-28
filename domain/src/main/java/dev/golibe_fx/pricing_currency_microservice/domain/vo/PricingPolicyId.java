package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.util.Objects;
import java.util.UUID;

public class PricingPolicyId {
    private UUID id;

    public PricingPolicyId(UUID id) {
        this.id = id;
    }

    public UUID getId() {
        return id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PricingPolicyId)) return false;
        PricingPolicyId PricingPolicyId = (PricingPolicyId) o;
        return Objects.equals(id, PricingPolicyId.id);
    }


}