package dev.golibe_fx.pricing_currency_microservice.infrastructure.exception;

public class ExchangeRateUnavailableException extends InfrastructureException {
    public ExchangeRateUnavailableException(String message) {
        super(message);
    }
}
