package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.util.Objects;
import java.util.UUID;

public class EditionId {

    private UUID id;



    public EditionId (UUID id ) {this.id  = id; }

    public UUID getId() {
        return id;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EditionId)) return false;
        EditionId EditionId = (EditionId) o;
        return Objects.equals(id, EditionId.id);
    }
}
