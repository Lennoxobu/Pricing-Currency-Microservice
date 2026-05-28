package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain event indicating that a promotional coupon has expired.
 *
 * This event is published when a coupon's validity period has ended
 * and it can no longer be redeemed.
 */
public class PromoExpiredEvent extends AbstractDomainEvent {

    private final String couponCode;
    private final String couponName;
    private final Instant occurredAt;

    public PromoExpiredEvent(String couponCode, String couponName, Instant occurredAt) {
        this.couponCode = Objects.requireNonNull(couponCode);
        this.couponName = Objects.requireNonNull(couponName);
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }

    public String getCouponCode() { return couponCode; }
    public String getCouponName() { return couponName; }
    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.PROMO_EXPIRED;
    }

    public String getMessage () {
        return "PromoExpiredEvent: {" + "\n" + "CouponCode: " + getCouponCode()
            + "\n" +"CouponName: " + getCouponName() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}
