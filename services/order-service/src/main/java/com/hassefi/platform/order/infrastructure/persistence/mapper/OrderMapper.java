package com.hassefi.platform.order.infrastructure.persistence.mapper;

import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderItemEmbeddable;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderJpaEntity;

import java.util.Currency;
import java.util.List;
import java.util.Objects;

public final class OrderMapper {

    private OrderMapper() {
    }

    public static OrderJpaEntity toNewEntity(Order order) {
        Objects.requireNonNull(order, "Order is required");

        List<OrderItemEmbeddable> items = order.getItems()
                .stream()
                .map(OrderMapper::toEmbeddable)
                .toList();

        return new OrderJpaEntity(
                order.getId(),
                order.getCustomerId(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getTotalAmount().amount(),
                order.getTotalAmount().currency().getCurrencyCode(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items
        );
    }

    public static Order toDomain(OrderJpaEntity entity) {
        Objects.requireNonNull(entity, "Order entity is required");

        Currency currency = Currency.getInstance(
                entity.getCurrency()
        );

        List<OrderItem> items = entity.getItems()
                .stream()
                .map(item -> toDomainItem(item, currency))
                .toList();

        return Order.restore(
                entity.getId(),
                entity.getCustomerId(),
                entity.getCustomerEmail(),
                items,
                new Money(entity.getTotalAmount(), currency),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static OrderItemEmbeddable toEmbeddable(
            OrderItem item
    ) {
        return new OrderItemEmbeddable(
                item.productId(),
                item.productName(),
                item.quantity(),
                item.unitPrice().amount()
        );
    }

    private static OrderItem toDomainItem(
            OrderItemEmbeddable item,
            Currency currency
    ) {
        return new OrderItem(
                item.getProductId(),
                item.getProductName(),
                item.getQuantity(),
                new Money(item.getUnitPrice(), currency)
        );
    }
}