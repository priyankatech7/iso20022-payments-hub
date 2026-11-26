package com.priyankatech.payments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PaymentStatusTest {

    @ParameterizedTest
    @CsvSource({
            "RECEIVED, VALIDATED, true",
            "RECEIVED, REJECTED, true",
            "VALIDATED, SENT_TO_GATEWAY, true",
            "SENT_TO_GATEWAY, SETTLED, true",
            "SENT_TO_GATEWAY, REJECTED, true",
            "VALIDATED, SETTLED, false",
            "SETTLED, REJECTED, false",
            "REJECTED, SETTLED, false",
            "RECEIVED, SENT_TO_GATEWAY, false"
    })
    void allowsOnlyLegalTransitions(PaymentStatus from, PaymentStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    void settledAndRejectedAreTerminal() {
        assertThat(PaymentStatus.SETTLED.isTerminal()).isTrue();
        assertThat(PaymentStatus.REJECTED.isTerminal()).isTrue();
        assertThat(PaymentStatus.SENT_TO_GATEWAY.isTerminal()).isFalse();
    }

    @Test
    void paymentRejectsIllegalTransitionAndKeepsReason() {
        Payment p = Payment.receive("key-1", "Debtor", "AE070331234567890123456", "EBILAEAD",
                "Creditor", "GB29NWBK60161331926819", "NWBKGB2L", new BigDecimal("10.00"), "AED", null);

        assertThatThrownBy(() -> p.transitionTo(PaymentStatus.SETTLED, null))
                .isInstanceOf(IllegalStateException.class);

        assertThat(p.transitionTo(PaymentStatus.REJECTED, "AM02: limit")).isEqualTo(PaymentStatus.RECEIVED);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REJECTED);
        assertThat(p.getRejectReason()).isEqualTo("AM02: limit");
    }
}
