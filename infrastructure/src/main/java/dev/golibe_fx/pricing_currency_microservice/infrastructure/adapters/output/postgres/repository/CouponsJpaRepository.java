package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;




import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.CouponsEntityJpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CouponsJpaRepository  extends JpaRepository<CouponsEntityJpa, UUID> {

    List<CouponsEntityJpa> findAllByCurrency (CouponsEntityJpa.DomainCurrency currency );
    List<CouponsEntityJpa> findAllByStatus (boolean isActive );
    Optional<CouponsEntityJpa> findByCode (String couponCode);
    List<CouponsEntityJpa> findAllByType (CouponsEntityJpa.CouponPromoType type);


    /**
     * Finds active coupons whose end date falls inside the supplied window.
     *
     * @param windowStart inclusive lower bound, normally "now"
     * @param windowEnd   inclusive upper bound, normally "now + n days"
     * @return the coupons expiring inside the window, never null
     */
    @Query("SELECT coupon FROM CouponsEntityJpa coupon "
            + "WHERE coupon.isActive = true "
            + "AND coupon.endDate IS NOT NULL "
            + "AND coupon.endDate BETWEEN :windowStart AND :windowEnd "
            + "ORDER BY coupon.endDate ASC")
    List<CouponsEntityJpa> findAllExpiringBetween(@Param("windowStart") Date windowStart,
                                                  @Param("windowEnd") Date windowEnd);

    // Need extended SQL queries
    @Query(
            "SELECT coupon FROM CouponsEntityJpa coupon "
                    + "WHERE coupon.isActive = true "
                    + "AND coupon.createdAt IS NOT NULL "
                    + "AND coupon.createdAt BETWEEN :windowStart AND :windowEnd "
                    + "ORDER BY coupon.createdAt ASC"
    )
    List<CouponsEntityJpa> findAllCreatedBetween (@Param("windowStart")Date startDate ,
                                                  @Param("windowEnd")Date endDate );













}
