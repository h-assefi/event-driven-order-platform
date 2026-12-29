package com.hassefi.platform.order.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record OrderStatusResponse(

        UUID orderId,
        String status,
        Instant updatedAt

) {
}
