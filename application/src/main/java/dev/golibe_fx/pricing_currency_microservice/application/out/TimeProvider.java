package dev.golibe_fx.pricing_currency_microservice.application.out;

import java.time.Instant;

public interface TimeProvider {
    Instant now ();

}
