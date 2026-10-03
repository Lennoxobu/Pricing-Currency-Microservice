package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity;


import jakarta.annotation.Nullable;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;


import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Data
@Entity
@NoArgsConstructor
@Table(name = "pricing_policy")
public class PricingPolicyEntityJpa {



    /**
     * Status enumeration for pricing policy lifecycle management.
     */
    public enum Status { ACTIVE, DEACTIVATED, DELETED }


    @Id
    @Column(name = "pricing_policy_id" , updatable = false ,  nullable = false)
    private UUID pricingPolicyId;


    @Column(name = "edition_id")
    private UUID editionId;

    @Column(name = "event_id")
    private UUID eventId;


    // To Flatten
    // private VotePrice votePrice;
    @Column(name = "voteprice_min_qty" )
    private int votePriceMinQty;
    @Column(name = "voteprice_step_qty")
    private int votePriceStepQty;

    @Column(name = "voteprice_cap")
    @Nullable
    private Integer votePriceCapQty;


    private String moneyCurrency;
    private String moneyValue;


    @Nullable
    private UUID couponId;

    @Enumerated(EnumType.STRING)
    private Status status;



    // Lifecycle fields
    private Instant createdAt;
    private Instant updatedAt;






}
