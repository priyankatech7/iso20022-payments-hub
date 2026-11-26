package com.priyankatech.payments.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.priyankatech.payments.config.AppProperties;
import com.priyankatech.payments.messaging.GatewayStatus;
import com.priyankatech.payments.messaging.PaymentInstruction;

class SwiftGatewaySimulatorTest {

    private final AppProperties props = new AppProperties(
            new AppProperties.Topics("out", "status"),
            new AppProperties.Gateway(new BigDecimal("1000000.00"), "BLOCKED"),
            new AppProperties.Outbox(100));

    private final SwiftGatewaySimulator gateway = new SwiftGatewaySimulator(null, null, props);

    @Test
    void settlesNormalPayment() {
        GatewayStatus s = gateway.decide(instruction("Gulf Supplies FZE", "5000.00"), "MSG1");
        assertThat(s.transactionStatus()).isEqualTo(GatewayStatus.SETTLED);
    }

    @Test
    void rejectsAmountAboveLimitWithAm02() {
        GatewayStatus s = gateway.decide(instruction("Gulf Supplies FZE", "1000000.01"), "MSG2");
        assertThat(s.transactionStatus()).isEqualTo(GatewayStatus.REJECTED);
        assertThat(s.reasonCode()).isEqualTo("AM02");
    }

    @Test
    void rejectsScreeningHitWithRr04() {
        GatewayStatus s = gateway.decide(instruction("Blocked Imports Ltd", "100.00"), "MSG3");
        assertThat(s.reasonCode()).isEqualTo("RR04");
    }

    private static PaymentInstruction instruction(String creditor, String amount) {
        return new PaymentInstruction(UUID.randomUUID(), UUID.randomUUID(), "INV-1",
                "Debtor", "AE070331234567890123456", "EBILAEAD",
                creditor, "GB29NWBK60161331926819", "NWBKGB2L",
                new BigDecimal(amount), "AED", null);
    }
}
