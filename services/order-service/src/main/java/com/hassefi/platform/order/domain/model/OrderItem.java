package com.hassefi.platform.order.domain.model;

import java.util.Objects;
import java.util.UUID;

public record OrderItem(
        UUID productId,
        String productName,
        int quantity,
        Money unitPrice
) {

    public OrderItem {
        Objects.requireNonNull(productId, "Product ID is required");
        Objects.requireNonNull(unitPrice, "Unit price is required");

        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }

        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }

        if (unitPrice.amount() <= 0) {
            throw new IllegalArgumentException("Unit price must be positive");
        }

        productName = productName.trim();

        if (productName.length() > 255) {
            throw new IllegalArgumentException(
                    "Product name cannot exceed 255 characters"
            );
        }
    }

    public Money subtotal() {
        return unitPrice.multiply(quantity);
    }
}
