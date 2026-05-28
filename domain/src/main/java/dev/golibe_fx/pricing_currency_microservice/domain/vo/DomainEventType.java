package dev.golibe_fx.pricing_currency_microservice.domain.vo;

/**
 * Enumeration of all domain event types in the pricing and currency microservice.
 *
 * This enum defines the complete set of business events that can occur
 * within the pricing policy and promotion management domain.
 */
public enum DomainEventType {

    PRICE_RULE_CREATED,
    PRICE_RULE_UPDATED,
    PRICE_RULE_ACTIVATED,
    PRICE_RULE_DEACTIVATED,
    PRICE_RULE_DELETED,
    VOTE_PRICE_UPDATED,
    VOTE_PRICE_CAP_REMOVED,
    PROMO_CREATED,
    PROMO_UPDATED,
    PROMO_APPLIED_TO_PRICE,
    PROMO_REDEEMED,
    PROMO_EXPIRED,
    CURRENCY_RATE_UPDATED

}
