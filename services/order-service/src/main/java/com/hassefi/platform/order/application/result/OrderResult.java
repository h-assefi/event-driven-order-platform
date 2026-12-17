package com.hassefi.platform.order.application.result;

import com.hassefi.platform.order.domain.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResult(
        UUID orderId,
        UUID customerId,
        String customerEmail,
        OrderStatus status,
        long totalAmount,
        String currency,
        List<OrderItemResult> items,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public OrderResult {
        items = List.copyOf(items);
    }
}
