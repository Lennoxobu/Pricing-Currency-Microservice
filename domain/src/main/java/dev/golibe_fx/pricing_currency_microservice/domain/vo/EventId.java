package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.util.Objects;
import java.util.UUID;

public class EventId {


    private UUID id;


    public EventId(UUID id) {
        this.id = id;
    }

    public UUID getId() { return id; }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EventId)) return false;
        EventId EventId = (EventId) o;
        return Objects.equals(id, EventId.id);
    }
}
