package com.hassefi.platform.order.api.dto.response;

import java.util.UUID;

public record OrderItemResponse(
        UUID productId,
        String productName,
        int quantity,
        long unitPrice,
        long subtotal

) {
}
