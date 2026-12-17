package com.hassefi.platform.order.application.command;

import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PlaceOrderCommand(
        UUID customerId,
        String customerEmail,
        Currency currency,
        List<PlaceOrderItemCommand> items
) {
    public PlaceOrderCommand {
        Objects.requireNonNull(
                customerId, "Customer ID is required"
        );

        Objects.requireNonNull(
                customerEmail, "Customer email is required"
        );

        Objects.requireNonNull(
                currency, "Currency is required"
        );

        items = List.copyOf(
                Objects.requireNonNull(
                        items, "Order items are required"
                )
        );
    }
}
