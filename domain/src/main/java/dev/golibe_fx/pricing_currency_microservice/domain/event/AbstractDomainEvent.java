package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.time.Instant;

public abstract class AbstractDomainEvent implements DomainEvent {

    private final Instant occurredAt = Instant.now();



    @Override
    public abstract Instant occurredAt();


    // Classes that extend from this will provide their own implementation
    @Override
    public abstract DomainEventType eventType();

}
