package ru.ik.fileconverter.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic fileConversionRequestsTopic() {
        return TopicBuilder.name("file-conversion-requests")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic fileConversionResultsTopic() {
        return TopicBuilder.name("file-conversion-results")
                .partitions(1)
                .replicas(1)
                .build();
    }
}
