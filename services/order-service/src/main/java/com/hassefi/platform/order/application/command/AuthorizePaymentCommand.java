package com.hassefi.platform.order.application.command;

import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record AuthorizePaymentCommand(
        UUID orderId,
        UUID paymentId,
        long amount,
        Currency currency
) {
    public AuthorizePaymentCommand {
        Objects.requireNonNull(
                orderId, "Order ID is required"
        );

        Objects.requireNonNull(
                paymentId, "Payment ID is required"
        );

        Objects.requireNonNull(
                currency, "Currency is required"
        );

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be positive"
            );
        }
    }
}
