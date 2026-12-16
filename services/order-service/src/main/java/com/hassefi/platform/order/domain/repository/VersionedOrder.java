package com.hassefi.platform.order.domain.repository;

import com.hassefi.platform.order.domain.model.Order;

import java.util.Objects;

public record VersionedOrder(
        Order order,
        long version
) {
    public VersionedOrder {
        Objects.requireNonNull(order, "Order is required");

        if (version < 0) {
            throw new IllegalArgumentException("Order version cannot be negative");
        }
    }
}
