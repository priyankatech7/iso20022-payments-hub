package com.priyankatech.payments.gateway;

import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import com.priyankatech.payments.messaging.PaymentInstruction;

/**
 * Builds an ISO 20022 FI-to-FI customer credit transfer (pacs.008.001.08) for one payment.
 * Covers the fields a cross-border SWIFT CBPR+ message needs for this demo; it is not a
 * full schema implementation.
 */
public final class Pacs008Builder {

    public static final String NAMESPACE = "urn:iso:std:iso:20022:tech:xsd:pacs.008.001.08";
    private static final DateTimeFormatter ISO_SECONDS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

    private Pacs008Builder() {
    }

    public static String build(PaymentInstruction p, String messageId, Instant createdAt, LocalDate settlementDate) {
        String amount = p.amount().setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        StringBuilder x = new StringBuilder(2048);
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        x.append("<Document xmlns=\"").append(NAMESPACE).append("\">\n");
        x.append("  <FIToFICstmrCdtTrf>\n");
        x.append("    <GrpHdr>\n");
        tag(x, 6, "MsgId", messageId);
        tag(x, 6, "CreDtTm", ISO_SECONDS.format(createdAt));
        tag(x, 6, "NbOfTxs", "1");
        x.append("      <SttlmInf>\n");
        tag(x, 8, "SttlmMtd", "INDA");
        x.append("      </SttlmInf>\n");
        x.append("    </GrpHdr>\n");
        x.append("    <CdtTrfTxInf>\n");
        x.append("      <PmtId>\n");
        tag(x, 8, "InstrId", p.instructionId());
        tag(x, 8, "EndToEndId", p.paymentId().toString().replace("-", "").substring(0, 32));
        tag(x, 8, "UETR", p.uetr().toString());
        x.append("      </PmtId>\n");
        x.append("      <IntrBkSttlmAmt Ccy=\"").append(escape(p.currency())).append("\">")
                .append(amount).append("</IntrBkSttlmAmt>\n");
        tag(x, 6, "IntrBkSttlmDt", settlementDate.toString());
        tag(x, 6, "ChrgBr", "SHAR");
        party(x, "Dbtr", p.debtorName());
        account(x, "DbtrAcct", p.debtorIban());
        agent(x, "DbtrAgt", p.debtorBic());
        agent(x, "CdtrAgt", p.creditorBic());
        party(x, "Cdtr", p.creditorName());
        account(x, "CdtrAcct", p.creditorIban());
        if (p.remittanceInfo() != null && !p.remittanceInfo().isBlank()) {
            x.append("      <RmtInf>\n");
            tag(x, 8, "Ustrd", p.remittanceInfo());
            x.append("      </RmtInf>\n");
        }
        x.append("    </CdtTrfTxInf>\n");
        x.append("  </FIToFICstmrCdtTrf>\n");
        x.append("</Document>\n");
        return x.toString();
    }

    private static void party(StringBuilder x, String name, String partyName) {
        x.append("      <").append(name).append(">\n");
        tag(x, 8, "Nm", partyName);
        x.append("      </").append(name).append(">\n");
    }

    private static void account(StringBuilder x, String name, String iban) {
        x.append("      <").append(name).append(">\n");
        x.append("        <Id>\n");
        tag(x, 10, "IBAN", iban);
        x.append("        </Id>\n");
        x.append("      </").append(name).append(">\n");
    }

    private static void agent(StringBuilder x, String name, String bic) {
        x.append("      <").append(name).append(">\n");
        x.append("        <FinInstnId>\n");
        tag(x, 10, "BICFI", bic);
        x.append("        </FinInstnId>\n");
        x.append("      </").append(name).append(">\n");
    }

    private static void tag(StringBuilder x, int indent, String name, String value) {
        x.append(" ".repeat(indent)).append('<').append(name).append('>')
                .append(escape(value)).append("</").append(name).append(">\n");
    }

    static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
