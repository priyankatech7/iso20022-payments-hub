package com.priyankatech.payments.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IbanAndBicTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "AE070331234567890123456",        // UAE
            "SA0380000000608010167519",       // Saudi Arabia
            "GB29NWBK60161331926819",
            "DE89 3704 0044 0532 0130 00",    // spaces are allowed in input
            "gb29nwbk60161331926819"          // lower case is normalised
    })
    void acceptsValidIbans(String iban) {
        assertThat(Iban.isValid(iban)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "AE070331234567890123457",        // bad checksum
            "AE07033123456789012345",         // wrong length for UAE
            "XX00",
            "1234567890123456"
    })
    void rejectsInvalidIbans(String iban) {
        assertThat(Iban.isValid(iban)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"EBILAEAD", "NWBKGB2L", "CHASUS33XXX", "nbadaeaa"})
    void acceptsValidBics(String bic) {
        assertThat(Bic.isValid(bic)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"EBILAE", "EBIL1EAD", "CHASUS33XX", ""})
    void rejectsInvalidBics(String bic) {
        assertThat(Bic.isValid(bic)).isFalse();
    }
}
