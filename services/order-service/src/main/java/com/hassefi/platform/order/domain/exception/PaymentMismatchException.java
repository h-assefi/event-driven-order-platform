package com.hassefi.platform.order.domain.exception;

import com.hassefi.platform.order.domain.model.Money;

import java.util.UUID;

public class PaymentMismatchException extends RuntimeException {
    public PaymentMismatchException(UUID orderId,
                                    Money expected,
                                    Money actual) {
        super(
                "Payment mismatch for order %s: expected %s, received %s"
                        .formatted(orderId, expected, actual)
        );
    }
}
