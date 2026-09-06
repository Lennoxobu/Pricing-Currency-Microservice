package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;


import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.PricingPolicyEntityJpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Repository
public interface PricingPolicyJpaRepository extends JpaRepository<PricingPolicyEntityJpa, UUID> {


    List<PricingPolicyEntityJpa>  findAllByEventId (UUID eventId );
    List<PricingPolicyEntityJpa> findAllEditionId (UUID editionId);
    List<PricingPolicyEntityJpa> findAllByStatus (PricingPolicyEntityJpa.Status status);


    // SQL -> method

    @Query(
            "SELECT coupon FROM PricingPolicyEntityJpa  pricingPolicy  "
                    + "WHERE pricingPolicy.status = ACTIVE "
                    + "AND pricingPolicy.createdAt IS NOT NULL "
                    + "AND pricingPolicy.createdAt BETWEEN :windowStart AND :windowEnd "
                    + "ORDER BY pricingPolicy.createdAt ASC"
    )

    List<PricingPolicyEntityJpa> findAllActiveCreatedBetween (@Param("windowStart")Date startDate , @Param("windowEnd")Date endDate );




    List<PricingPolicyEntityJpa> findAllByCouponId (UUID couponId);





}
