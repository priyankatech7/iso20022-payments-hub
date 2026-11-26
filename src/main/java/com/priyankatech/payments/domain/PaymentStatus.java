package com.priyankatech.payments.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a cross-border payment. Each state lists the states it may move to,
 * so an illegal transition (for example SETTLED back to SENT_TO_GATEWAY) fails fast.
 */
public enum PaymentStatus {

    SETTLED,
    REJECTED,
    SENT_TO_GATEWAY,
    VALIDATED,
    RECEIVED;

    private Set<PaymentStatus> next;

    static {
        SETTLED.next = EnumSet.noneOf(PaymentStatus.class);
        REJECTED.next = EnumSet.noneOf(PaymentStatus.class);
        SENT_TO_GATEWAY.next = EnumSet.of(SETTLED, REJECTED);
        VALIDATED.next = EnumSet.of(SENT_TO_GATEWAY, REJECTED);
        RECEIVED.next = EnumSet.of(VALIDATED, REJECTED);
    }

    public boolean canTransitionTo(PaymentStatus target) {
        return next.contains(target);
    }

    public boolean isTerminal() {
        return next.isEmpty();
    }
}
