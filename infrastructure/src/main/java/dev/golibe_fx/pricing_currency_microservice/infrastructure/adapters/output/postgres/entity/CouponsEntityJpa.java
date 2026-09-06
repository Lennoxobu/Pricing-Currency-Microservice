package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.postgres.entity;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private CouponPromoType type;


//    Flatten money value object
    @Column(name = "coupon_amount_off")
    private Optional<Double> amountOff;
    @Column(name = "amount_off_curency")
    private Optional<String> amountOffCurrency;


    @Column(name = "coupon_percent_off")
    private Optional<Double> percentOff;


    @Column (name = "coupon_start_date")
    private Optional<Date> startDate;

    @Column(name =  "coupon_end_date")
    private Optional<Date> endDate;



    @Column(name = "coupon_max_users")
    private int maxUsers;


    @Column(name = "coupon_times_used")
    private int timesUsed;

    private List<DomainCurrency> currenciesAllowed;

    @Column(name = "coupon_isActive" ,  nullable = false )
    private boolean isActive;

    private Instant createdAt;
    private Instant updatedAt;





}
