package com.hassefi.platform.order.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderRestorationTest {

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Currency USD =
            Currency.getInstance("USD");

    private static final UUID ORDER_ID = UUID.randomUUID();

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    private static final Instant CREATED_AT =
            Instant.parse("2026-01-01T10:00:00Z");

    private static final Instant UPDATED_AT =
            CREATED_AT.plusSeconds(60);

    private OrderItem createItem() {
        return new OrderItem(
                UUID.randomUUID(),
                "Keyboard",
                2,
                new Money(2500, EUR)
        );
    }

    private Order restore(
            List<OrderItem> items,
            Money total,
            OrderStatus status,
            Instant updatedAt
    ) {
        return Order.restore(
                ORDER_ID,
                CUSTOMER_ID,
                "customer@example.com",
                items,
                total,
                status,
                CREATED_AT,
                updatedAt
        );
    }

    @Test
    void shouldRestorePaidOrder() {
        var items = List.of(createItem());

        var order = restore(
                items,
                new Money(5000, EUR),
                OrderStatus.PAID,
                UPDATED_AT
        );

        assertEquals(ORDER_ID, order.getId());
        assertEquals(CUSTOMER_ID, order.getCustomerId());
        assertEquals(
                "customer@example.com",
                order.getCustomerEmail()
        );
        assertEquals(items, order.getItems());
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(CREATED_AT, order.getCreatedAt());
        assertEquals(UPDATED_AT, order.getUpdatedAt());
        assertEquals(
                new Money(5000, EUR),
                order.getTotalAmount()
        );
    }

    @Test
    void shouldRestoreFailedOrder() {
        var order = restore(
                List.of(createItem()),
                new Money(5000, EUR),
                OrderStatus.PAYMENT_FAILED,
                UPDATED_AT
        );

        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                order.getStatus()
        );
    }

    @Test
    void shouldRejectIncorrectPersistedTotal() {
        assertThrows(
                IllegalArgumentException.class,
                () -> restore(
                        List.of(createItem()),
                        new Money(9999, EUR),
                        OrderStatus.PAID,
                        UPDATED_AT
                )
        );
    }

    @Test
    void shouldRejectInvalidTimestamps() {
        assertThrows(
                IllegalArgumentException.class,
                () -> restore(
                        List.of(createItem()),
                        new Money(5000, EUR),
                        OrderStatus.PAID,
                        CREATED_AT.minusSeconds(1)
                )
        );
    }

    @Test
    void shouldRejectEmptyItems() {
        assertThrows(
                IllegalArgumentException.class,
                () -> restore(
                        List.of(),
                        Money.zero(EUR),
                        OrderStatus.PENDING_PAYMENT,
                        CREATED_AT
                )
        );
    }

    @Test
    void shouldRejectCurrencyMismatch() {
        assertThrows(
                IllegalArgumentException.class,
                () -> restore(
                        List.of(createItem()),
                        new Money(5000, USD),
                        OrderStatus.PAID,
                        UPDATED_AT
                )
        );
    }

    @Test
    void shouldProtectRestoredItems() {
        var items = new ArrayList<>(
                List.of(createItem())
        );

        var order = restore(
                items,
                new Money(5000, EUR),
                OrderStatus.PAID,
                UPDATED_AT
        );

        items.clear();

        assertEquals(1, order.getItems().size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> order.getItems().clear()
        );
    }
}