package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.messaging.kafka;

import dev.golibe_fx.pricing_currency_microservice.application.out.DomainEventPublisherOutput;
import dev.golibe_fx.pricing_currency_microservice.domain.event.DomainEvent;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.config.KafkaTopicsProperties;
import org.apache.avro.specific.SpecificRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;


/**
 * Publishes DomainEvents as Avro SpecificRecords to Kafka.
 * - Resolves Avro via EventMapperRegistry
 * - Resolves topic via KafkaTopicsProperties (with optional fallback)
 * - Derives a key reflectively (cached)
 * - Logs async result using CompletableFuture callbacks
 */


public class KafkaDomainEventPublisherAdapter implements DomainEventPublisherOutput {


    private static final Logger log = LoggerFactory.getLogger(KafkaDomainEventPublisherAdapter.class);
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

        Objects.requireNonNull(event, "event must not be null");

        SpecificRecord avro = mapperRegistry.toAvro(event);

        String topic = resolveTopic(event);
        if (topic == null) {
            throw new IllegalArgumentException("No topic configured (and no fallback) for event type: "
                    + event.getClass().getName());
        }

        String key = deriveKey(event).orElse(null);
        long start = System.nanoTime();

        CompletableFuture<SendResult<String, SpecificRecord>> future =
                kafkaTemplate.send(topic, key, avro);

        future.whenComplete((result, ex) -> {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            String eventType = event.getClass().getSimpleName();

            if (ex != null) {
                log.error("Kafka publish FAILED: eventType={} topic={} key={} elapsedMs={} cause={}",
                        eventType, topic, key, elapsedMs, ex.getMessage(), ex);
                return;
            }

            if (result != null) {
                RecordMetadata meta = result.getRecordMetadata();
                log.debug("Kafka publish OK: eventType={} topic={} partition={} offset={} key={} ts={} elapsedMs={}",
                        eventType,
                        topic,
                        meta.partition(),
                        meta.offset(),
                        key,
                        Instant.ofEpochMilli(meta.timestamp()),
                        elapsedMs
                );
            } else {
                log.warn("Kafka publish completed with null result: eventType={} topic={} key={} elapsedMs={}",
                        eventType, topic, key, elapsedMs);
            }
        });
    }





    /* ========================= Internal helpers ========================= */

    private String resolveTopic(DomainEvent event) {
        String configured = topics.getTopicForEvent(event.getClass());
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        if (!enableFallbackTopicNaming) {
            return null;
        }
        return fallbackTopicName(event.getClass().getSimpleName());
    }

    private String fallbackTopicName(String simpleName) {
        return simpleName
                .replaceAll("([a-z])([A-Z])", "$1-$2")
                .toLowerCase(Locale.ROOT);
    }

    private Optional<String> deriveKey(DomainEvent event) {
        Optional<Method> m = keyMethodCache.computeIfAbsent(
                event.getClass(),
                cls -> KEY_METHOD_CANDIDATES.stream()
                        .map(name -> findNoArgMethod(cls, name))
                        .filter(Optional::isPresent)
                        .map(Optional::get)
                        .findFirst()
                        .or(() -> Optional.empty())
        );

        if (m.isEmpty()) {
            return Optional.empty();
        }

        try {
            Object val = m.get().invoke(event);
            return val == null ? Optional.empty() : Optional.of(val.toString());
        } catch (ReflectiveOperationException ex) {
            log.debug("Key extraction failed for event {} via method {}: {}",
                    event.getClass().getSimpleName(), m.get().getName(), ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Method> findNoArgMethod(Class<?> type, String name) {
        try {
            Method method = type.getMethod(name);
            if (method.getParameterCount() == 0) {
                method.setAccessible(true);
                return Optional.of(method);
            }
            return Optional.empty();
        } catch (NoSuchMethodException e) {
            return Optional.empty();
        }
    }

}


