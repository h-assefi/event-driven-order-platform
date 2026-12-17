package com.hassefi.platform.order.application.result;

import java.util.UUID;

public record OrderItemResult(
        UUID productId,
        String productName,
        int quantity,
        long unitPrice,
        long subtotal
) {
}
