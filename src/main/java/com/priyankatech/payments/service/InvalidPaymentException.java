package com.priyankatech.payments.service;

/** A request that is well-formed but breaks a business rule (returned as HTTP 422). */
public class InvalidPaymentException extends RuntimeException {

    public InvalidPaymentException(String message) {
        super(message);
    }
}
