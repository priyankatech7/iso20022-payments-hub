package com.priyankatech.payments.api;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.priyankatech.payments.domain.Payment;
import com.priyankatech.payments.service.PaymentService;
import com.priyankatech.payments.service.PaymentService.CreateResult;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    /**
     * Submits a cross-border payment. Retrying with the same Idempotency-Key returns the
     * original payment (HTTP 200) instead of creating a duplicate.
     */
    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request) {

        if (idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new IllegalArgumentException("Idempotency-Key must be 1-64 characters");
        }

        CreateResult result;
        try {
            result = service.create(idempotencyKey, request);
        } catch (DataIntegrityViolationException race) {
            // Two concurrent requests with the same key: the loser returns the winner's payment.
            Payment existing = service.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> race);
            result = new CreateResult(existing, false);
        }

        Payment p = result.payment();
        PaymentResponse body = PaymentResponse.of(p, service.history(p.getId()));
        return result.created()
                ? ResponseEntity.created(URI.create("/api/v1/payments/" + p.getId())).body(body)
                : ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable UUID id) {
        return PaymentResponse.of(service.get(id), service.history(id));
    }
}
