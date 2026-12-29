package com.hassefi.platform.order.api.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(

        UUID orderId,
        UUID customerId,
        String customerEmail,
        String status,
        long totalAmount,
        String currency,
        List<OrderItemResponse> items,
        Instant createdAt,
        Instant updatedAt

) {

    public OrderResponse {
        items = List.copyOf(items);
    }
}
