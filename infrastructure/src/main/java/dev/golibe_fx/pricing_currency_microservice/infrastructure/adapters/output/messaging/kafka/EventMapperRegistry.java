package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka.EventMappers.AvroEventMapper;
import org.apache.avro.specific.SpecificRecord;
import org.springframework.stereotype.Component;


import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Registry that holds AvroEventMappers discovered via component scanning.
 * Exact class match is attempted first; if none found and fallbackAssignablesEnabled = true,
 * it will attempt to find the first mapper whose supports() type is assignable from the event's class.
 */

@Component
public class EventMapperRegistry  {


    private final Map<Class<? extends DomainEvent>, AvroEventMapper<? extends DomainEvent>> exactRegistry = new HashMap<>();
    private final List<AvroEventMapper<? extends DomainEvent>> allMappers;
    private final boolean fallbackAssignablesEnabled = true; // toggle if you want strict-only


    public EventMapperRegistry(List<? extends AvroEventMapper<? extends DomainEvent>> mappers ) {
        this.allMappers = List.copyOf(mappers);

        for (AvroEventMapper<? extends DomainEvent> mapper : allMappers) {

            Class<? extends DomainEvent> type  = mapper.supports();
            AvroEventMapper<? extends DomainEvent> previous = exactRegistry.put (type , mapper);


            if (previous != null ) {
                throw new IllegalStateException(
                        "Duplicate AvroEventMapper for type " + type.getName() + ": " +
                                previous.getClass().getName() + " and " + mapper.getClass().getName()
                );
            }

        }

    }

    @SuppressWarnings("unchecked")
    public <T extends DomainEvent> SpecificRecord toAvro(T event) {
        if (event == null) {
            throw new IllegalArgumentException("Event must not be null");
        }
        Class<?> eventClass = event.getClass();

        // 1. Exact match
        AvroEventMapper<T> mapper = (AvroEventMapper<T>) exactRegistry.get(eventClass);
        if (mapper != null) {
            return mapper.toAvro(event);
        }

        // 2. Fallback: first mapper whose supports() is assignable from event class
        if (fallbackAssignablesEnabled) {
            Optional<AvroEventMapper<? extends DomainEvent>> candidate =
                    allMappers.stream()
                            .filter(m -> m.supports().isAssignableFrom(eventClass))
                            .findFirst();

            if (candidate.isPresent()) {
                return ((AvroEventMapper<T>) candidate.get()).toAvro(event);
            }
        }

        String supported = exactRegistry.keySet()
                .stream()
                .map(Class::getName)
                .sorted()
                .collect(Collectors.joining(", "));
        throw new IllegalArgumentException(
                "No Avro mapper found for event type: " + eventClass.getName() +
                        (supported.isEmpty() ? " (registry is empty)" : ". Supported types: " + supported)
        );
    }
}
