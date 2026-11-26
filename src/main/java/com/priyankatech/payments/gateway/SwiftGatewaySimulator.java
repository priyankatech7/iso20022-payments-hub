package com.priyankatech.payments.gateway;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyankatech.payments.config.AppProperties;
import com.priyankatech.payments.messaging.GatewayStatus;
import com.priyankatech.payments.messaging.PaymentInstruction;

/**
 * Stands in for the bank's SWIFT connectivity. It turns each instruction into a pacs.008
 * message, applies simple rules (amount limit, simulated sanctions screening) and replies
 * with a pacs.002-style status. In a real bank this would be a separate service.
 */
@Component
public class SwiftGatewaySimulator {

    private static final Logger log = LoggerFactory.getLogger(SwiftGatewaySimulator.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper objectMapper;
    private final AppProperties props;

    public SwiftGatewaySimulator(KafkaTemplate<String, String> kafka, ObjectMapper objectMapper, AppProperties props) {
        this.kafka = kafka;
        this.objectMapper = objectMapper;
        this.props = props;
    }

    @KafkaListener(topics = "${app.topics.outbound}", groupId = "swift-gateway-simulator")
    public void onInstruction(String json) throws Exception {
        PaymentInstruction instruction = objectMapper.readValue(json, PaymentInstruction.class);
        String messageId = "MSG" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);

        String pacs008 = Pacs008Builder.build(instruction, messageId, Instant.now(), LocalDate.now(ZoneOffset.UTC));
        log.info("Built pacs.008 {} for payment {}:\n{}", messageId, instruction.paymentId(), pacs008);

        GatewayStatus status = decide(instruction, messageId);
        kafka.send(props.topics().status(), instruction.paymentId().toString(), objectMapper.writeValueAsString(status))
                .get(10, TimeUnit.SECONDS);
    }

    GatewayStatus decide(PaymentInstruction p, String messageId) {
        AppProperties.Gateway rules = props.gateway();
        if (p.amount().compareTo(rules.maxAmount()) > 0) {
            return new GatewayStatus(p.paymentId(), p.uetr(), messageId, GatewayStatus.REJECTED,
                    "AM02", "Amount exceeds the maximum allowed");
        }
        if (p.creditorName().toUpperCase(Locale.ROOT).contains(rules.blockedNameKeyword().toUpperCase(Locale.ROOT))) {
            return new GatewayStatus(p.paymentId(), p.uetr(), messageId, GatewayStatus.REJECTED,
                    "RR04", "Regulatory reason (simulated screening hit)");
        }
        return new GatewayStatus(p.paymentId(), p.uetr(), messageId, GatewayStatus.SETTLED, null, null);
    }
}
