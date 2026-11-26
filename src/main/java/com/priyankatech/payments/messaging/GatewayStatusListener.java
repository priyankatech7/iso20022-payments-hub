package com.priyankatech.payments.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.service.PaymentLifecycle;

/** Applies gateway status reports to the payment. Safe to receive the same report twice. */
@Component
public class GatewayStatusListener {

    private final PaymentLifecycle lifecycle;
    private final ObjectMapper objectMapper;

    public GatewayStatusListener(PaymentLifecycle lifecycle, ObjectMapper objectMapper) {
        this.lifecycle = lifecycle;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.topics.status}", groupId = "payments-hub")
    public void onStatus(String json) throws Exception {
        GatewayStatus status = objectMapper.readValue(json, GatewayStatus.class);
        if (status.isSettled()) {
            lifecycle.transition(status.paymentId(), PaymentStatus.SETTLED, null);
        } else {
            lifecycle.transition(status.paymentId(), PaymentStatus.REJECTED,
                    status.reasonCode() + ": " + status.reasonText());
        }
    }
}
