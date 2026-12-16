package com.hassefi.platform.order.domain.model;

import com.hassefi.platform.order.domain.exception.InvalidOrderStateException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Currency USD = Currency.getInstance("USD");

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private OrderItem createItem(
            int quantity,
            long price,
            Currency currency
    ) {
        return new OrderItem(
                UUID.randomUUID(),
                "Test Product",
                quantity,
                new Money(price, currency)
        );
    }

    private Order createOrder(List<OrderItem> items) {
        return Order.create(
                UUID.randomUUID(),
                "customer@example.com",
                EUR,
                items,
                NOW
        );
    }

    @Test
    void shouldCreateOrderWithPendingPaymentStatus() {
        var order = createOrder(
                List.of(createItem(2, 1000, EUR))
        );

        assertNotNull(order.getId());
        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                order.getStatus());

        assertEquals(NOW, order.getCreatedAt());
        assertEquals(NOW, order.getUpdatedAt());
    }

    @Test
    void shouldCalculateTotalAmount() {
        var order = createOrder(
                List.of(
                        createItem(2, 1000, EUR),
                        createItem(3, 500, EUR)
                )
        );

        assertEquals(
                new Money(3500, EUR),
                order.getTotalAmount()
        );
    }

    @Test
    void shouldRejectEmptyOrder() {
        assertThrows(
                IllegalArgumentException.class,
                () -> createOrder(List.of())
        );
    }

    @Test
    void shouldRejectMixedCurrencies() {
        assertThrows(
                IllegalArgumentException.class,
                () -> createOrder(
                        List.of(
                                createItem(1, 1000, EUR),
                                createItem(2, 1000, USD)
                        )
                )
        );
    }

    @Test
    void shouldProtectItemsFromExternalModification() {
        var items = new ArrayList<OrderItem>();

        items.add(createItem(1, 1000, EUR));

        var order = createOrder(items);

        items.clear();

        assertEquals(1, order.getItems().size());
        assertEquals(
                new Money(1000, EUR),
                order.getTotalAmount()
        );
    }

    @Test
    void shouldExposeUnmodifiableItems() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> order.getItems().clear()
        );
    }

    @Test
    void shouldMarkOrderAsPaid() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        var paymentTime = NOW.plusSeconds(10);

        order.markAsPaid(paymentTime);

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(paymentTime, order.getUpdatedAt());
        assertEquals(NOW, order.getCreatedAt());
    }

    @Test
    void shouldMarkOrderAsPaymentFailed() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        var failureTime = NOW.plusSeconds(10);

        order.markAsPaymentFailed(failureTime);

        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        assertEquals(failureTime, order.getUpdatedAt());
    }

    @Test
    void shouldRejectTransitionFromPaidToPaymentFailed() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        order.markAsPaid(NOW.plusSeconds(10));

        assertThrows(
                InvalidOrderStateException.class,
                () -> order.markAsPaymentFailed(NOW.plusSeconds(20))
        );

        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void shouldRejectTransitionFromPaymentFailedToPaid() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        order.markAsPaymentFailed(NOW.plusSeconds(10));

        assertThrows(
                InvalidOrderStateException.class,
                () -> order.markAsPaid(NOW.plusSeconds(20))
        );

        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
    }

    @Test
    void shouldRejectDuplicatePaymentTransition() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        order.markAsPaid(NOW.plusSeconds(10));

        assertThrows(
                InvalidOrderStateException.class,
                () -> order.markAsPaid(NOW.plusSeconds(20))
        );
    }

    @Test
    void shouldRejectTransitionBeforeCreationTime() {
        var order = createOrder(
                List.of(createItem(1, 1000, EUR))
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> order.markAsPaid(NOW.minusSeconds(1))
        );

        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        assertEquals(NOW, order.getUpdatedAt());
    }

    @Test
    void shouldRejectTotalAmountOverflow() {
        assertThrows(
                ArithmeticException.class,
                () -> createOrder(
                        List.of(
                                createItem(1, Long.MAX_VALUE, EUR),
                                createItem(2, 1, EUR)
                        ))
        );
    }
}