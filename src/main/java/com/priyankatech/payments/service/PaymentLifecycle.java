package com.priyankatech.payments.service;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.priyankatech.payments.domain.Payment;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.domain.PaymentStatusHistory;
import com.priyankatech.payments.repository.PaymentRepository;
import com.priyankatech.payments.repository.PaymentStatusHistoryRepository;

/**
 * Single place where payment status changes happen, so every change is validated
 * against the state machine and written to the audit trail.
 */
@Component
public class PaymentLifecycle {

    private static final Logger log = LoggerFactory.getLogger(PaymentLifecycle.class);

    private final PaymentRepository payments;
    private final PaymentStatusHistoryRepository history;

    public PaymentLifecycle(PaymentRepository payments, PaymentStatusHistoryRepository history) {
        this.payments = payments;
        this.history = history;
    }

    /**
     * Applies a status change. Duplicate deliveries (same target again, or a payment already in a
     * final state) are ignored, which makes the Kafka consumers idempotent. A change that arrives
     * too early (for example a settlement before the SENT status is committed) throws, so the
     * Kafka error handler retries it.
     */
    @Transactional
    public void transition(UUID paymentId, PaymentStatus target, String reason) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));

        if (payment.getStatus() == target || payment.getStatus().isTerminal()) {
            log.info("Ignoring duplicate transition of {} to {} (current {})", paymentId, target, payment.getStatus());
            return;
        }
        PaymentStatus previous = payment.transitionTo(target, reason);
        history.save(new PaymentStatusHistory(paymentId, previous, target, reason));
        log.info("Payment {} moved {} -> {}{}", paymentId, previous, target, reason == null ? "" : " (" + reason + ")");
    }

    /** Records the initial state of a newly received payment. */
    @Transactional
    public void recordReceived(Payment payment) {
        history.save(new PaymentStatusHistory(payment.getId(), null, payment.getStatus(), null));
    }
}
