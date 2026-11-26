package com.priyankatech.payments.messaging;

import java.math.BigDecimal;
import java.util.UUID;

import com.priyankatech.payments.domain.Payment;

/** Event published on the outbound topic once a payment is validated. */
public record PaymentInstruction(
        UUID paymentId,
        UUID uetr,
        String instructionId,
        String debtorName,
        String debtorIban,
        String debtorBic,
        String creditorName,
        String creditorIban,
        String creditorBic,
        BigDecimal amount,
        String currency,
        String remittanceInfo) {

    public static PaymentInstruction from(Payment p) {
        return new PaymentInstruction(p.getId(), p.getUetr(), p.getIdempotencyKey(),
                p.getDebtorName(), p.getDebtorIban(), p.getDebtorBic(),
                p.getCreditorName(), p.getCreditorIban(), p.getCreditorBic(),
                p.getAmount(), p.getCurrency(), p.getRemittanceInfo());
    }
}
