package dev.golibe_fx.pricing_currency_microservice.application.out;

public interface PricingPolicyEventPublisher extends DomainEventPublisherOutput {

    void publishPricingPolicyEventCreated (String PricingPolicyId ,  String payload);
}
