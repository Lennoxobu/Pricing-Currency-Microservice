package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka.EventMappers;

import dev.golibe_fx.pricing_currency_microservice.domain.event.PriceRuleCreatedEvent;
import org.apache.avro.specific.SpecificRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.stereotype.Component;


@Component
public class PriceRuleCreatedAvroMapper implements  AvroEventMapper<PriceRuleCreatedEvent> {


    private final Delegate delegate;



    public PriceRuleCreatedAvroMapper(Delegate delegate ) {

        this.delegate = delegate;
    }

    /**
     * @return the exact domain event class this mapper supports (no wildcards).
     */
    @Override
    public Class<PriceRuleCreatedEvent> supports() {
        return PriceRuleCreatedEvent.class;
    }

    /**
     * Convert a domain event to its Avro representation.
     *
     * @param event domain event (non-null)
     * @return Avro SpecificRecord
     */
    @Override
    public SpecificRecord toAvro(PriceRuleCreatedEvent event) {
//        return delegate.toAvro();
        return null;
    }




//    @Mapper ()
    interface  Delegate {
//        @Mapping(target = "userId", expression = "java(domainEvent.getUserId().toString())")
//        @Mapping(target = "occurredAt", expression = "java(domainEvent.occurredAt().truncatedTo(java.time.temporal.ChronoUnit.MILLIS))")
//        @Mapping(target = "eventType", expression = "java(DomainEventType.valueOf(domainEvent.eventType().name()))")
//        toAvro(UserAddressUpdatedEvent domainEvent);
//
    }
}
