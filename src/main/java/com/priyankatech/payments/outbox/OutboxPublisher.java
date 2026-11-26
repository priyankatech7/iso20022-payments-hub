package com.priyankatech.payments.outbox;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.priyankatech.payments.config.AppProperties;
import com.priyankatech.payments.domain.OutboxEvent;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.repository.OutboxRepository;
import com.priyankatech.payments.service.PaymentLifecycle;

/**
 * Polls unpublished outbox rows and sends them to Kafka. Rows are locked with
 * SELECT ... FOR UPDATE SKIP LOCKED, so several instances can run side by side
 * without publishing the same event twice.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final PaymentLifecycle lifecycle;
    private final AppProperties props;

    public OutboxPublisher(OutboxRepository outbox, KafkaTemplate<String, String> kafka,
                           PaymentLifecycle lifecycle, AppProperties props) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.lifecycle = lifecycle;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:500}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = outbox.findByPublishedAtIsNullOrderByCreatedAtAsc(Limit.of(props.outbox().batchSize()));
        for (OutboxEvent event : batch) {
            try {
                // Key by payment id so all events for one payment land on the same partition, in order.
                kafka.send(event.getTopic(), event.getAggregateId().toString(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                // Leave this and later rows unpublished; the next poll retries them in order.
                log.warn("Kafka publish failed for outbox event {}, will retry: {}", event.getId(), e.getMessage());
                return;
            }
            event.markPublished();
            if (event.getTopic().equals(props.topics().outbound())) {
                lifecycle.transition(event.getAggregateId(), PaymentStatus.SENT_TO_GATEWAY, null);
            }
        }
    }
}
