package com.priyankatech.payments.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "payment")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, unique = true, updatable = false)
    private String idempotencyKey;

    /** Unique end-to-end transaction reference, as used for SWIFT gpi tracking. */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID uetr;

    @Column(name = "debtor_name", nullable = false)
    private String debtorName;

    @Column(name = "debtor_iban", nullable = false)
    private String debtorIban;

    @Column(name = "debtor_bic", nullable = false)
    private String debtorBic;

    @Column(name = "creditor_name", nullable = false)
    private String creditorName;

    @Column(name = "creditor_iban", nullable = false)
    private String creditorIban;

    @Column(name = "creditor_bic", nullable = false)
    private String creditorBic;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "remittance_info")
    private String remittanceInfo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Payment() {
        // for JPA
    }

    public static Payment receive(String idempotencyKey, String debtorName, String debtorIban, String debtorBic,
                                  String creditorName, String creditorIban, String creditorBic,
                                  BigDecimal amount, String currency, String remittanceInfo) {
        Payment p = new Payment();
        p.id = UUID.randomUUID();
        p.uetr = UUID.randomUUID();
        p.idempotencyKey = idempotencyKey;
        p.debtorName = debtorName;
        p.debtorIban = debtorIban;
        p.debtorBic = debtorBic;
        p.creditorName = creditorName;
        p.creditorIban = creditorIban;
        p.creditorBic = creditorBic;
        p.amount = amount;
        p.currency = currency;
        p.remittanceInfo = remittanceInfo;
        p.status = PaymentStatus.RECEIVED;
        p.createdAt = Instant.now();
        p.updatedAt = p.createdAt;
        return p;
    }

    /**
     * Moves the payment to a new state, enforcing the lifecycle rules in {@link PaymentStatus}.
     *
     * @return the previous status, for the audit trail
     */
    public PaymentStatus transitionTo(PaymentStatus target, String reason) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("Payment " + id + " cannot move from " + status + " to " + target);
        }
        PaymentStatus previous = status;
        status = target;
        if (target == PaymentStatus.REJECTED) {
            rejectReason = reason;
        }
        updatedAt = Instant.now();
        return previous;
    }

    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public UUID getUetr() { return uetr; }
    public String getDebtorName() { return debtorName; }
    public String getDebtorIban() { return debtorIban; }
    public String getDebtorBic() { return debtorBic; }
    public String getCreditorName() { return creditorName; }
    public String getCreditorIban() { return creditorIban; }
    public String getCreditorBic() { return creditorBic; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getRemittanceInfo() { return remittanceInfo; }
    public PaymentStatus getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
