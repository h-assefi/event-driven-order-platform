package com.hassefi.platform.order.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Currency;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class OrderItemTest {
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    void shouldCalculateSubtotal() {
        var item = new OrderItem(
                UUID.randomUUID(),
                "Mechanical Keyboard",
                3,
                new Money(4999, EUR)
        );

        assertEquals(new Money(14997, EUR), item.subtotal());
    }

    @Test
    void shouldRejectInvalidQuantity() {
        assertThrows(
                IllegalArgumentException.class,
                ()->new OrderItem(
                        UUID.randomUUID(),
                        "Keyboard",
                        0,
                        new Money(4999, EUR)
                )
        );
    }

    @Test
    void shouldRejectZeroUnitPrice() {
        assertThrows(
                IllegalArgumentException.class,
                ()-> new OrderItem(
                        UUID.randomUUID(),
                        "Keyboard",
                        1,
                        Money.zero(EUR)
                )
        );
    }

    @Test
    void shouldRejectBlankProductName() {
        assertThrows(
                IllegalArgumentException.class,
                ()-> new OrderItem(
                        UUID.randomUUID(),
                        " ",
                        1,
                        new Money(4999, EUR)
                )
        );
    }
}
