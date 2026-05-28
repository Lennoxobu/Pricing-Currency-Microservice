package dev.golibe_fx.pricing_currency_microservice.domain.event;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainEventType;

import java.time.Instant;

public interface DomainEvent {

    Instant occurredAt();


    DomainEventType eventType();

}
