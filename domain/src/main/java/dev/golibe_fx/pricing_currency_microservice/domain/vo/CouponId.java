package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.util.Objects;
import java.util.UUID;

public class CouponId {



    private UUID id;


    public CouponId (UUID id ) {this.id  = id; }

    public UUID getId() {
        return id;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CouponId)) return false;
        CouponId CouponId = (CouponId) o;
        return Objects.equals(id, CouponId.id);
    }

}
