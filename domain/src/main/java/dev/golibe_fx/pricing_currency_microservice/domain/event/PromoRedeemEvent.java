package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain event indicating that a promotional coupon has been redeemed.
 *
 * This event is published when a coupon is successfully redeemed,
 * tracking usage and redemption count changes.
 */
public class PromoRedeemEvent extends AbstractDomainEvent {

    private final String couponCode;
    private final String couponName;
    private final int timesUsed;
    private final Instant occurredAt;

    public PromoRedeemEvent(String couponCode, String couponName, int timesUsed, Instant occurredAt) {
        this.couponCode = Objects.requireNonNull(couponCode);
        this.couponName = Objects.requireNonNull(couponName);
        this.timesUsed = timesUsed;
        this.occurredAt = Objects.requireNonNull(occurredAt);
    }

    public String getCouponCode() { return couponCode; }
    public String getCouponName() { return couponName; }
    public int getTimesUsed() { return timesUsed; }
    @Override
    public Instant occurredAt() { return occurredAt; }

    @Override
    public DomainEventType eventType() {
        return DomainEventType.PROMO_REDEEMED;
    }

    public String getMessage () {
        return "PromoRedeemEvent: {" + "\n" + "CouponCode: " + getCouponCode()
            + "\n" +"CouponName: " + getCouponName() +
            "\n" + "TimesUsed: " + getTimesUsed() +
            "\n" + "occurred at: " + occurredAt() + "}";
    }
}
