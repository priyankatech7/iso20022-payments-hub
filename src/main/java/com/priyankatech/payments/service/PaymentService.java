package com.priyankatech.payments.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyankatech.payments.api.CreatePaymentRequest;
import com.priyankatech.payments.config.AppProperties;
import com.priyankatech.payments.domain.OutboxEvent;
import com.priyankatech.payments.domain.Payment;
import com.priyankatech.payments.domain.PaymentStatus;
import com.priyankatech.payments.domain.PaymentStatusHistory;
import com.priyankatech.payments.messaging.PaymentInstruction;
import com.priyankatech.payments.repository.OutboxRepository;
import com.priyankatech.payments.repository.PaymentRepository;
import com.priyankatech.payments.repository.PaymentStatusHistoryRepository;
import com.priyankatech.payments.validation.Iban;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final OutboxRepository outbox;
    private final PaymentStatusHistoryRepository history;
    private final PaymentLifecycle lifecycle;
    private final ObjectMapper objectMapper;
    private final AppProperties props;

    public PaymentService(PaymentRepository payments, OutboxRepository outbox,
                          PaymentStatusHistoryRepository history, PaymentLifecycle lifecycle,
                          ObjectMapper objectMapper, AppProperties props) {
        this.payments = payments;
        this.outbox = outbox;
        this.history = history;
        this.lifecycle = lifecycle;
        this.objectMapper = objectMapper;
        this.props = props;
    }

    public record CreateResult(Payment payment, boolean created) {
    }

    /**
     * Accepts a payment exactly once per idempotency key. The payment, its audit rows and the
     * outbox event are written in one transaction.
     */
    @Transactional
    public CreateResult create(String idempotencyKey, CreatePaymentRequest req) {
        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new CreateResult(existing.get(), false);
        }

        String debtorIban = Iban.normalize(req.debtor().iban());
        String creditorIban = Iban.normalize(req.creditor().iban());
        if (debtorIban.equals(creditorIban)) {
            throw new InvalidPaymentException("Debtor and creditor accounts must be different");
        }

        Payment payment = Payment.receive(idempotencyKey,
                req.debtor().name(), debtorIban, req.debtor().bic().toUpperCase(Locale.ROOT),
                req.creditor().name(), creditorIban, req.creditor().bic().toUpperCase(Locale.ROOT),
                req.amount(), req.currency(), req.remittanceInfo());
        payments.saveAndFlush(payment);
        lifecycle.recordReceived(payment);
        lifecycle.transition(payment.getId(), PaymentStatus.VALIDATED, null);

        outbox.save(new OutboxEvent(payment.getId(), props.topics().outbound(),
                toJson(PaymentInstruction.from(payment))));
        return new CreateResult(payment, true);
    }

    @Transactional(readOnly = true)
    public Optional<Payment> findByIdempotencyKey(String key) {
        return payments.findByIdempotencyKey(key);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID id) {
        return payments.findById(id).orElseThrow(() -> new PaymentNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<PaymentStatusHistory> history(UUID id) {
        return history.findByPaymentIdOrderByIdAsc(id);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise event", e);
        }
    }
}
