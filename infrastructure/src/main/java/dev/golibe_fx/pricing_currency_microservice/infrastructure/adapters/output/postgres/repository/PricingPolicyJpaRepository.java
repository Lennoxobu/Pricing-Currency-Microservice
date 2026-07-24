package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;


import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PricingPolicyJpaRepository extends JpaRepository<PricingPolicyEntityJpa, UUID> {
}
