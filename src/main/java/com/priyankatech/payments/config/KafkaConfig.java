package com.priyankatech.payments.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import com.fasterxml.jackson.core.JsonProcessingException;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic outboundTopic(AppProperties props) {
        return TopicBuilder.name(props.topics().outbound()).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic statusTopic(AppProperties props) {
        return TopicBuilder.name(props.topics().status()).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic outboundDeadLetterTopic(AppProperties props) {
        return TopicBuilder.name(props.topics().outbound() + ".DLT").partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic statusDeadLetterTopic(AppProperties props) {
        return TopicBuilder.name(props.topics().status() + ".DLT").partitions(3).replicas(1).build();
    }

    /**
     * Retries a failing record with exponential back-off (0.5s, 1s, 2s, 4s), then parks it on
     * "&lt;topic&gt;.DLT" for investigation. Malformed JSON goes straight to the dead-letter topic.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
        ExponentialBackOff backOff = new ExponentialBackOff(500L, 2.0);
        backOff.setMaxElapsedTime(8_000L);
        DefaultErrorHandler handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), backOff);
        handler.addNotRetryableExceptions(JsonProcessingException.class);
        return handler;
    }
}
