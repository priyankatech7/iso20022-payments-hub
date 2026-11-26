package com.priyankatech.payments.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import com.priyankatech.payments.messaging.PaymentInstruction;

class Pacs008BuilderTest {

    private final UUID paymentId = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");
    private final UUID uetr = UUID.fromString("eb6305c9-1f7f-49de-aed0-16487c27b42d");

    @Test
    void buildsWellFormedPacs008WithKeyFields() throws Exception {
        PaymentInstruction p = new PaymentInstruction(paymentId, uetr, "INV-2026-001",
                "Al Noor Trading LLC", "AE070331234567890123456", "EBILAEAD",
                "Smith & Sons <UK>", "GB29NWBK60161331926819", "NWBKGB2L",
                new BigDecimal("2500"), "AED", "Invoice 2026-001");

        String xml = Pacs008Builder.build(p, "MSG123", Instant.parse("2026-11-27T10:15:30Z"), LocalDate.of(2026, 11, 27));

        Document doc = parse(xml);
        XPath xp = XPathFactory.newInstance().newXPath();
        assertThat(doc.getDocumentElement().getNamespaceURI()).isEqualTo(Pacs008Builder.NAMESPACE);
        assertThat(xp.evaluate("//*[local-name()='MsgId']", doc)).isEqualTo("MSG123");
        assertThat(xp.evaluate("//*[local-name()='CreDtTm']", doc)).isEqualTo("2026-11-27T10:15:30Z");
        assertThat(xp.evaluate("//*[local-name()='UETR']", doc)).isEqualTo(uetr.toString());
        assertThat(xp.evaluate("//*[local-name()='IntrBkSttlmAmt']", doc)).isEqualTo("2500.00");
        assertThat(xp.evaluate("//*[local-name()='IntrBkSttlmAmt']/@Ccy", doc)).isEqualTo("AED");
        assertThat(xp.evaluate("//*[local-name()='DbtrAgt']//*[local-name()='BICFI']", doc)).isEqualTo("EBILAEAD");
        // Special characters are escaped and survive the round trip.
        assertThat(xp.evaluate("//*[local-name()='Cdtr']/*[local-name()='Nm']", doc)).isEqualTo("Smith & Sons <UK>");
    }

    @Test
    void omitsRemittanceWhenBlank() {
        PaymentInstruction p = new PaymentInstruction(paymentId, uetr, "INV-1", "A", "AE070331234567890123456",
                "EBILAEAD", "B", "GB29NWBK60161331926819", "NWBKGB2L", new BigDecimal("1.00"), "USD", " ");

        String xml = Pacs008Builder.build(p, "MSG1", Instant.now(), LocalDate.now());

        assertThat(xml).doesNotContain("<RmtInf>");
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
}
