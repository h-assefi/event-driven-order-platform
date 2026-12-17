package com.hassefi.platform.order.application.mapper;

import com.hassefi.platform.order.application.result.OrderItemResult;
import com.hassefi.platform.order.application.result.OrderResult;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.repository.VersionedOrder;

import java.util.List;
import java.util.Objects;

public final class OrderResultMapper {
    private OrderResultMapper() {
    }

    public static OrderResult toResult(
            VersionedOrder versionedOrder
    ) {
        Objects.requireNonNull(
                versionedOrder, "Versioned order is required"
        );

        Order order = versionedOrder.order();

        List<OrderItemResult> items = order.getItems()
                .stream()
                .map(OrderResultMapper::toItemResult)
                .toList();

        return new OrderResult(
                order.getId(),
                order.getCustomerId(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getTotalAmount().amount(),
                order.getTotalAmount()
                        .currency()
                        .getCurrencyCode(),
                items,
                order.getCreatedAt(),
                order.getUpdatedAt(),
                versionedOrder.version()
        );
    }

    private static OrderItemResult toItemResult(
            OrderItem item
    ) {
        return new OrderItemResult(
                item.productId(),
                item.productName(),
                item.quantity(),
                item.unitPrice().amount(),
                item.subtotal().amount()
        );
    }
}
