package dev.golibe_fx.pricing_currency_microservice.infrastructure.config;

import org.apache.avro.specific.SpecificRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

public class KafkaAvroProducerConfig {


    private final KafkaProperties kafkaProperties;

    public KafkaAvroProducerConfig(KafkaProperties kafkaProperties) {
        this.kafkaProperties = kafkaProperties;
    }



    @Bean
    public ProducerFactory<String , SpecificRecord> avroProducerFactory() {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildProducerProperties(null));

        // Ensure serializers (will not override if already set in application.yml)
        props.putIfAbsent(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.putIfAbsent(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                io.confluent.kafka.serializers.KafkaAvroSerializer.class);

        // Fallback schema registry URL if not provided
        props.putIfAbsent("schema.registry.url", "http://schema-registry:8081");

        // Optional (uncomment as policy):
        // props.putIfAbsent("auto.register.schemas", false);
        // props.putIfAbsent("value.subject.name.strategy", "io.confluent.kafka.serializers.subject.TopicNameStrategy");

        return new DefaultKafkaProducerFactory<>(props);
    }


    @Bean
    public KafkaTemplate<String, SpecificRecord> avroKafkaTemplate(
            ProducerFactory<String, SpecificRecord> avroProducerFactory) {
        KafkaTemplate<String, SpecificRecord> template = new KafkaTemplate<>(avroProducerFactory);
        // Optional: set a default topic if you want:
        // template.setDefaultTopic("some-default-topic");
        return template;
    }


    /**
     * Generic template (optional). Remove if you prefer only the typed template.
     */
    @Bean
    public KafkaTemplate<String, Object> genericKafkaTemplate(KafkaProperties kafkaProperties) {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildProducerProperties(null ));
        props.putIfAbsent(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.putIfAbsent(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                io.confluent.kafka.serializers.KafkaAvroSerializer.class);
        props.putIfAbsent("schema.registry.url", "http://schema-registry:8081");

        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props));
    }






}
