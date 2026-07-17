package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka.EventMappers;


import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import org.apache.avro.specific.SpecificRecord;


/**
 * Maps a concrete DomainEvent subtype into an Avro SpecificRecord.
 *
 * @param <T> domain event type handled by this mapper
 */

public interface AvroEventMapper <T extends DomainEvent>  {

    /**
     * @return the exact domain event class this mapper supports (no wildcards).
     */

    Class<T> supports ();


    /**
     * Convert a domain event to its Avro representation.
     *
     * @param event domain event (non-null)
     * @return Avro SpecificRecord
     */

    SpecificRecord toAvro(T event);




}
