package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;




import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.CouponsEntityJpa;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public interface CouponsJpaRepository  extends JpaRepository<CouponsEntityJpa, UUID> {


    // ============================================
    // Inherited reads, re-declared to attach the fetch graph
    // ============================================
    //
    // CrudRepository supplies these without a graph, so currenciesAllowed stays lazy and
    // the mapper throws LazyInitializationException when it streams the collection after
    // the transaction has closed. Re-declaring them here is the only way to attach the
    // graph to a method this interface does not otherwise author.

    /**
     * Finds a coupon by its primary key, with its allowed currencies fetched.
     *
     * @param couponId the coupon primary key
     * @return the coupon, or empty when no row matches
     */
    @Override
    @EntityGraph(attributePaths = {"currenciesAllowed"})
    Optional<CouponsEntityJpa> findById(UUID couponId);

    /**
     * Finds every coupon whose primary key is in the supplied collection, with their
     * allowed currencies fetched.
     *
     * @param couponIds the coupon primary keys to load
     * @return the matching coupons, never null
     */
    @Override
    @EntityGraph(attributePaths = {"currenciesAllowed"})
    List<CouponsEntityJpa> findAllById(Iterable<UUID> couponIds);

    /**
     * Retrieves every coupon, with their allowed currencies fetched.
     *
     * @return all coupons, never null
     */
    @Override
    @EntityGraph(attributePaths = {"currenciesAllowed"})
    List<CouponsEntityJpa> findAll();



    @EntityGraph(attributePaths = {"currenciesAllowed"})
    @Query("SELECT DISTINCT coupon FROM CouponsEntityJpa coupon "
            + "JOIN coupon.currenciesAllowed currency "
            + "WHERE currency IN :currencies")
    List<CouponsEntityJpa> findAllByAllowedCurrencyIn(
            @Param("currencies") Collection<CouponsEntityJpa.DomainCurrency>
                    currencies);


    @EntityGraph(attributePaths = {"currenciesAllowed"})
    Optional<CouponsEntityJpa> findByCode (String couponCode);


    @EntityGraph(attributePaths = {"currenciesAllowed"})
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
    @EntityGraph(attributePaths = {"currenciesAllowed"})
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
    @EntityGraph(attributePaths = {"currenciesAllowed"})
    List<CouponsEntityJpa> findAllCreatedBetween (@Param("windowStart")Date windowStart ,
                                                  @Param("windowEnd")Date windowEnd );













}
