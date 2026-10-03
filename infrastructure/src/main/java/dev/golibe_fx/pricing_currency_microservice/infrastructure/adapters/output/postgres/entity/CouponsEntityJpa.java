package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity;


import jakarta.annotation.Nullable;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Entity
@Data
@NoArgsConstructor
@Table(name = "coupons")
public class CouponsEntityJpa {


    public enum CouponPromoType { FIXED_AMOUNT , PERCENTAGE };

    public enum DomainCurrency { GBP  , USD , NGN , CAD };




    @Id
    @Column(name = "coupon_id" , updatable = false , nullable = false)
    private UUID couponId;


    @Column(name = "coupon_name")
    private String name;


    @Column(name = "coupon_code")
    private String code;

    @Column(name = "coupon_type")
    @Enumerated(EnumType.STRING)
    private CouponPromoType type;


//    Flatten money value object
    @Column(name = "coupon_amount_off")
    @Nullable
    private Double amountOff;

    @Column(name = "amount_off_curency")
    private String amountOffCurrency;


    // Boxed so that "no percentage discount configured" round-trips as SQL NULL rather than 0.0,
    // which the domain would otherwise rehydrate as a real 0% discount.
    @Column(name = "coupon_percent_off")
    @Nullable
    private Double percentOff;


    @Column (name = "coupon_start_date")
    private Date startDate;

    @Column(name =  "coupon_end_date")
    private Date endDate;



    @Column(name = "coupon_max_users")
    private int maxUsers;


    @Column(name = "coupon_times_used")
    private int timesUsed;



    @ElementCollection(fetch = FetchType.LAZY)
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "coupon_allowed_currency",
            joinColumns = @JoinColumn(name = "coupon_id")
    )
    @Column(name = "currency")

    private List<DomainCurrency> currenciesAllowed;

    @Column(name = "coupon_isActive" ,  nullable = false )
    private boolean isActive;

    private Instant createdAt;
    private Instant updatedAt;





}
