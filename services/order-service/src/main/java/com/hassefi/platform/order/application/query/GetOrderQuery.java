package com.hassefi.platform.order.application.query;

import java.util.Objects;
import java.util.UUID;

public record GetOrderQuery(UUID orderId) {
    public GetOrderQuery {
        Objects.requireNonNull(
                orderId, "Order ID is required"
        );
    }
}
