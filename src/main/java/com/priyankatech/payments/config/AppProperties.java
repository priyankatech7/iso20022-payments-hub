package com.priyankatech.payments.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings bound from the {@code app.*} keys in application.yml.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Topics topics, Gateway gateway, Outbox outbox) {

    public record Topics(String outbound, String status) {
    }

    /**
     * Rules used by the mock SWIFT gateway.
     *
     * @param maxAmount          payments above this amount are rejected with ISO reason code AM02
     * @param blockedNameKeyword creditor names containing this keyword are rejected with RR04 (simulated screening)
     */
    public record Gateway(BigDecimal maxAmount, String blockedNameKeyword) {
    }

    public record Outbox(int batchSize) {
    }
}
