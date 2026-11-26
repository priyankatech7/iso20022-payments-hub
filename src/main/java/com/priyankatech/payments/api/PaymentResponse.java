package com.priyankatech.payments.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.priyankatech.payments.domain.Payment;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.domain.PaymentStatusHistory;

public record PaymentResponse(
        UUID id,
        UUID uetr,
        PaymentStatus status,
        String rejectReason,
        BigDecimal amount,
        String currency,
        String creditorName,
        Instant createdAt,
        Instant updatedAt,
        List<StatusChange> history) {

    public record StatusChange(PaymentStatus from, PaymentStatus to, String reason, Instant at) {
    }

    public static PaymentResponse of(Payment p, List<PaymentStatusHistory> history) {
        return new PaymentResponse(p.getId(), p.getUetr(), p.getStatus(), p.getRejectReason(),
                p.getAmount(), p.getCurrency(), p.getCreditorName(), p.getCreatedAt(), p.getUpdatedAt(),
                history.stream()
                        .map(h -> new StatusChange(h.getFromStatus(), h.getToStatus(), h.getReason(), h.getChangedAt()))
                        .toList());
    }
}
