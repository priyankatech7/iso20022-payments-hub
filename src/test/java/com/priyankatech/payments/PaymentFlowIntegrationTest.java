package com.priyankatech.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.repository.PaymentRepository;
import com.priyankatech.payments.repository.PaymentStatusHistoryRepository;

/**
 * End-to-end test against real PostgreSQL and Kafka (Testcontainers):
 * API -> outbox -> Kafka -> gateway (pacs.008) -> status topic -> payment updated.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PaymentFlowIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.8.0");

    @MockitoBean
    JwtDecoder jwtDecoder; // tokens are supplied by spring-security-test, no Keycloak needed

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PaymentRepository payments;
    @Autowired PaymentStatusHistoryRepository history;

    @Test
    void validPaymentIsSentAsPacs008AndSettles() throws Exception {
        UUID id = submit(UUID.randomUUID().toString(), "Gulf Supplies FZE", "2500.00");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(payments.findById(id).orElseThrow().getStatus()).isEqualTo(PaymentStatus.SETTLED));

        assertThat(history.findByPaymentIdOrderByIdAsc(id))
                .extracting(h -> h.getToStatus())
                .containsExactly(PaymentStatus.RECEIVED, PaymentStatus.VALIDATED,
                        PaymentStatus.SENT_TO_GATEWAY, PaymentStatus.SETTLED);

        mvc.perform(get("/api/v1/payments/" + id).with(jwt().authorities(() -> "SCOPE_payments:read")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SETTLED"));
    }

    @Test
    void sameIdempotencyKeyReturnsOriginalPayment() throws Exception {
        String key = UUID.randomUUID().toString();
        UUID first = submit(key, "Gulf Supplies FZE", "100.00");

        String body = mvc.perform(paymentRequest(key, "Gulf Supplies FZE", "100.00"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(objectMapper.readTree(body).get("id").asText()).isEqualTo(first.toString());
    }

    @Test
    void screeningHitIsRejectedWithReasonCode() throws Exception {
        UUID id = submit(UUID.randomUUID().toString(), "Blocked Imports Ltd", "100.00");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            var p = payments.findById(id).orElseThrow();
            assertThat(p.getStatus()).isEqualTo(PaymentStatus.REJECTED);
            assertThat(p.getRejectReason()).startsWith("RR04");
        });
    }

    @Test
    void invalidIbanIsRejectedUpFront() throws Exception {
        String json = requestJson("Gulf Supplies FZE", "100.00").replace("GB29NWBK60161331926819", "GB00NWBK60161331926819");
        mvc.perform(post("/api/v1/payments")
                        .with(jwt().authorities(() -> "SCOPE_payments:write"))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("creditor.iban must be a valid IBAN"));
    }

    @Test
    void missingScopeIsForbidden() throws Exception {
        mvc.perform(post("/api/v1/payments")
                        .with(jwt().authorities(() -> "SCOPE_payments:read"))
                        .header("Idempotency-Key", "k")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("X", "1.00")))
                .andExpect(status().isForbidden());
    }

    private UUID submit(String key, String creditor, String amount) throws Exception {
        String body = mvc.perform(paymentRequest(key, creditor, amount))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return UUID.fromString(node.get("id").asText());
    }

    private MockHttpServletRequestBuilder paymentRequest(String key, String creditor, String amount) {
        return post("/api/v1/payments")
                .with(jwt().authorities(() -> "SCOPE_payments:write"))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson(creditor, amount));
    }

    private static String requestJson(String creditor, String amount) {
        return """
                {
                  "debtor":   {"name": "Al Noor Trading LLC", "iban": "AE070331234567890123456", "bic": "EBILAEAD"},
                  "creditor": {"name": "%s", "iban": "GB29NWBK60161331926819", "bic": "NWBKGB2L"},
                  "amount": %s,
                  "currency": "AED",
                  "remittanceInfo": "Invoice 2026-001"
                }
                """.formatted(creditor, amount);
    }
}
