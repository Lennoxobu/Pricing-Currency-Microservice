package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.timeprovider;

import dev.golibe_fx.pricing_currency_microservice.application.out.TimeProvider;

import java.time.Instant;

public class SystemTimeProvider implements TimeProvider {


    @Override
    public Instant now() {
        return Instant.now();
    }
}
