package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka;

import dev.golibe_fx.pricing_currency_microservice.application.out.DomainEventPublisherOutput;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.config.KafkaTopicsProperties;
import org.apache.avro.specific.SpecificRecord;
import org.springframework.kafka.core.KafkaTemplate;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;


/**
 * Publishes DomainEvents as Avro SpecificRecords to Kafka.
 * - Resolves Avro via EventMapperRegistry
 * - Resolves topic via KafkaTopicsProperties (with optional fallback)
 * - Derives a key reflectively (cached)
 * - Logs async result using CompletableFuture callbacks
 */


public class KafkaDomainEventPublisherAdapter implements DomainEventPublisherOutput {

    private final KafkaTemplate<String, SpecificRecord> kafkaTemplate;
    private final KafkaTopicsProperties topics;
    private final EventMapperRegistry mapperRegistry;

    private final Map<Class<?>, Optional<Method>> keyMethodCache = new ConcurrentHashMap<>();

    private final boolean enableFallbackTopicNaming = true;

    private static final List<String> KEY_METHOD_CANDIDATES = List.of(
            "getUserId", "userId", "getAggregateId", "aggregateId", "getId", "id"
    );


    public KafkaDomainEventPublisherAdapter(KafkaTemplate<String, SpecificRecord> kafkaTemplate,
                                            KafkaTopicsProperties topics,
                                            EventMapperRegistry mapperRegistry) {

        this.kafkaTemplate = kafkaTemplate;
        this.topics = topics;
        this.mapperRegistry = mapperRegistry;
    }

    @Override
    public void publish(DomainEvent event) {
    }


}


