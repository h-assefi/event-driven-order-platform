package com.hassefi.platform.order.application.command;

import java.util.Objects;
import java.util.UUID;

public record PlaceOrderItemCommand(
        UUID productId,
        String productName,
        int quantity,
        long unitPrice
) {

    public PlaceOrderItemCommand{
        Objects.requireNonNull(
                productId,
                "Product ID is required"
        );

        Objects.requireNonNull(
                productName,
                "Product name is required"
        );
    }
}
