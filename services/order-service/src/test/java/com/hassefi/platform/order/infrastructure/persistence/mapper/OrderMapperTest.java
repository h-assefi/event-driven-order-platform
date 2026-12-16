package com.hassefi.platform.order.infrastructure.persistence.mapper;

import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderItemEmbeddable;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderJpaEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderMapperTest {

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Instant NOW =
            Instant.parse("2026-01-01T10:00:00Z");

    private Order createOrder() {
        return Order.create(
                UUID.randomUUID(),
                "customer@example.com",
                EUR,
                List.of(
                        new OrderItem(
                                UUID.randomUUID(),
                                "Keyboard",
                                1,
                                new Money(4999, EUR)
                        ),
                        new OrderItem(
                                UUID.randomUUID(),
                                "Mouse",
                                2,
                                new Money(1999, EUR)
                        )
                ),
                NOW
        );
    }

    @Test
    void shouldMapDomainToNewEntity() {
        var order = createOrder();

        var entity = OrderMapper.toNewEntity(order);

        assertEquals(order.getId(), entity.getId());
        assertEquals(order.getCustomerId(), entity.getCustomerId());
        assertEquals(
                order.getCustomerEmail(),
                entity.getCustomerEmail()
        );
        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                entity.getStatus()
        );
        assertEquals(8997L, entity.getTotalAmount());
        assertEquals("EUR", entity.getCurrency());
        assertEquals(NOW, entity.getCreatedAt());
        assertEquals(NOW, entity.getUpdatedAt());
        assertEquals(2, entity.getItems().size());
        assertNull(entity.getVersion());

        var firstItem = entity.getItems().getFirst();

        assertEquals(
                order.getItems().getFirst().productId(),
                firstItem.getProductId()
        );
        assertEquals("Keyboard", firstItem.getProductName());
        assertEquals(1, firstItem.getQuantity());
        assertEquals(4999L, firstItem.getUnitPrice());
    }

    @Test
    void shouldPreserveDomainStateDuringRoundTrip() {
        var original = createOrder();

        var entity = OrderMapper.toNewEntity(original);

        var restored = OrderMapper.toDomain(entity);

        assertEquals(original.getId(), restored.getId());
        assertEquals(
                original.getCustomerId(),
                restored.getCustomerId()
        );
        assertEquals(
                original.getCustomerEmail(),
                restored.getCustomerEmail()
        );
        assertEquals(
                original.getStatus(),
                restored.getStatus()
        );
        assertEquals(
                original.getTotalAmount(),
                restored.getTotalAmount()
        );
        assertEquals(
                original.getItems(),
                restored.getItems()
        );
        assertEquals(
                original.getCreatedAt(),
                restored.getCreatedAt()
        );
        assertEquals(
                original.getUpdatedAt(),
                restored.getUpdatedAt()
        );
    }

    @Test
    void shouldRestorePaidOrderFromEntity() {
        var original = createOrder();

        var entity = OrderMapper.toNewEntity(original);

        var paymentTime = NOW.plusSeconds(60);

        entity.updateState(
                OrderStatus.PAID,
                paymentTime
        );

        var restored = OrderMapper.toDomain(entity);

        assertEquals(original.getId(), restored.getId());
        assertEquals(OrderStatus.PAID, restored.getStatus());
        assertEquals(paymentTime, restored.getUpdatedAt());
        assertEquals(NOW, restored.getCreatedAt());
    }

    @Test
    void shouldRejectInconsistentPersistedTotal() {
        var entity = new OrderJpaEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "customer@example.com",
                OrderStatus.PENDING_PAYMENT,
                9999L,
                "EUR",
                NOW,
                NOW,
                List.of(
                        new OrderItemEmbeddable(
                                UUID.randomUUID(),
                                "Keyboard",
                                1,
                                4999L
                        )
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> OrderMapper.toDomain(entity)
        );
    }

    @Test
    void shouldRejectInvalidPersistedCurrency() {
        var entity = new OrderJpaEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "customer@example.com",
                OrderStatus.PENDING_PAYMENT,
                4999L,
                "INVALID",
                NOW,
                NOW,
                List.of(
                        new OrderItemEmbeddable(
                                UUID.randomUUID(),
                                "Keyboard",
                                1,
                                4999L
                        )
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> OrderMapper.toDomain(entity)
        );
    }
}