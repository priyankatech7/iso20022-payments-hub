package com.priyankatech.payments.messaging;

import java.util.UUID;

/**
 * Status report sent back by the gateway, modelled on an ISO 20022 pacs.002.
 *
 * @param transactionStatus ACSC (settlement completed) or RJCT (rejected)
 * @param reasonCode        ISO 20022 external status reason code, for example AM02 or RR04
 */
public record GatewayStatus(UUID paymentId, UUID uetr, String messageId,
                            String transactionStatus, String reasonCode, String reasonText) {

    public static final String SETTLED = "ACSC";
    public static final String REJECTED = "RJCT";

    public boolean isSettled() {
        return SETTLED.equals(transactionStatus);
    }
}
