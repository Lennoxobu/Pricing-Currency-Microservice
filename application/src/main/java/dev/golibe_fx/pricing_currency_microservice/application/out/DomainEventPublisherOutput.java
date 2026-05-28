package dev.golibe_fx.pricing_currency_microservice.application.out;


import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;


public interface DomainEventPublisherOutput {
    void publish(DomainEvent event);


}
