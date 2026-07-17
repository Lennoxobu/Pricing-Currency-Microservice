package dev.golibe_fx.pricing_currency_microservice.infrastructure.config;
//Flexible Properties Loader




import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.Map;

@Configuration
@ConfigurationProperties(prefix = "app.kafka")
public class KafkaTopicsProperties {

    private Map<String, String> topics;

    public Map<String, String> getTopics() {
        return topics;
    }

    public void setTopics(Map<String, String> topics) {
        this.topics = topics;
    }

    public String getTopicForEvent(Class<?> eventClass) {
        return topics.get(eventClass.getSimpleName());
    }
}
