package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;


import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface PricingPolicyJpaRepository extends JpaRepository<PricingPolicyEntityJpa, UUID> {


    List<PricingPolicyEntityJpa>  findAllByEventId (UUID eventId );
    List<PricingPolicyEntityJpa> findAllByEditionId (UUID editionId);
    List<PricingPolicyEntityJpa> findAllByStatus (PricingPolicyEntityJpa.Status status);


    // SQL -> method

    @Query(
            "SELECT pricingPolicy FROM PricingPolicyEntityJpa pricingPolicy "
            + "WHERE pricingPolicy.status = :status "
            + "AND pricingPolicy.createdAt >= :windowStart "
            + "AND pricingPolicy.createdAt <:windowEnd "
            + "ORDER BY pricingPolicy.createdAt ASC"
            )
    List<PricingPolicyEntityJpa> findAllActiveCreatedBetween(
            @Param("status") PricingPolicyEntityJpa.Status
                    status,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd);


    List<PricingPolicyEntityJpa> findAllByCouponId (UUID couponId);





}
