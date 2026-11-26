package com.priyankatech.payments.api;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.priyankatech.payments.validation.ValidBic;
import com.priyankatech.payments.validation.ValidCurrency;
import com.priyankatech.payments.validation.ValidIban;

public record CreatePaymentRequest(
        @NotNull @Valid Party debtor,
        @NotNull @Valid Party creditor,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @NotBlank @ValidCurrency String currency,
        @Size(max = 140) String remittanceInfo) {

    public record Party(
            @NotBlank @Size(max = 140) String name,
            @NotBlank @ValidIban String iban,
            @NotBlank @ValidBic String bic) {
    }
}
