package com.pulsetix.booking.config;

import com.pulsetix.common.event.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic ticketReservedTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_RESERVED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic ticketIssuedTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_ISSUED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic ticketFailedTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_FAILED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic ticketReservedDltTopic() {
        return TopicBuilder.name(KafkaTopics.TICKET_RESERVED_DLT).partitions(3).replicas(1).build();
    }
}
