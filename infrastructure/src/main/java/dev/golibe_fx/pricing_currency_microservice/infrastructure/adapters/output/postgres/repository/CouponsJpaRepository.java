package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.repository;




import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity.CouponsEntityJpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CouponsJpaRepository  extends JpaRepository<CouponsEntityJpa, UUID> {

    List<CouponsEntityJpa> findAllByCurrency (CouponsEntityJpa.DomainCurrency currency );
    List<CouponsEntityJpa> findAllByStatus (boolean isActive );
    CouponsEntityJpa findByCode (String couponCode);
    List<CouponsEntityJpa> findByType (CouponsEntityJpa.CouponPromoType type);










}
