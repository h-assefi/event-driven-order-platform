package com.hassefi.platform.order.integration;

import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.OrderRepository;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderRepositoryIT
        extends AbstractPostgresIntegrationTest {

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Instant NOW =
            Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM orders");
    }

    private Order createOrder() {

        return Order.create(
                UUID.randomUUID(),
                "customer@example.com",
                EUR,
                List.of(
                        new OrderItem(
                                UUID.randomUUID(),
                                "Mechanical Keyboard",
                                2,
                                new Money(4999, EUR)
                        ),
                        new OrderItem(
                                UUID.randomUUID(),
                                "Wireless Mouse",
                                1,
                                new Money(2999, EUR)
                        ),
                        new OrderItem(
                                UUID.randomUUID(),
                                "USB-C Hub",
                                3,
                                new Money(1999, EUR)
                        )
                ),
                NOW
        );
    }

    @Test
    void shouldPersistNewOrder() {

        Order order = createOrder();

        VersionedOrder result =
                orderRepository.insert(order);

        Long count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM orders
                        WHERE id = ?
                        """,
                Long.class,
                order.getId()
        );

        assertEquals(1L, count);

        assertEquals(
                order.getId(),
                result.order().getId()
        );

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                result.order().getStatus()
        );
    }

    @Test
    void shouldPersistAllOrderItems() {

        Order order = createOrder();

        orderRepository.insert(order);

        Long itemCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM order_items
                        WHERE order_id = ?
                        """,
                Long.class,
                order.getId()
        );

        assertEquals(3L, itemCount);

        Long persistedTotal = jdbcTemplate.queryForObject(
                """
                        SELECT SUM(quantity::bigint * unit_price)
                        FROM order_items
                        WHERE order_id = ?
                        """,
                Long.class,
                order.getId()
        );

        assertEquals(
                order.getTotalAmount().amount(),
                persistedTotal
        );
    }

    @Test
    void shouldReconstructCompleteAggregate() {

        Order original = createOrder();

        orderRepository.insert(original);

        VersionedOrder result =
                orderRepository.findById(original.getId())
                        .orElseThrow();

        Order restored = result.order();

        assertAll(
                () -> assertEquals(
                        original.getId(),
                        restored.getId()
                ),
                () -> assertEquals(
                        original.getCustomerId(),
                        restored.getCustomerId()
                ),
                () -> assertEquals(
                        original.getCustomerEmail(),
                        restored.getCustomerEmail()
                ),
                () -> assertEquals(
                        original.getItems(),
                        restored.getItems()
                ),
                () -> assertEquals(
                        original.getTotalAmount(),
                        restored.getTotalAmount()
                ),
                () -> assertEquals(
                        original.getStatus(),
                        restored.getStatus()
                ),
                () -> assertEquals(
                        original.getCreatedAt(),
                        restored.getCreatedAt()
                ),
                () -> assertEquals(
                        original.getUpdatedAt(),
                        restored.getUpdatedAt()
                )
        );

        assertNotSame(original, restored);
    }

    @Test
    void shouldPreserveOrderItemSequence() {

        Order original = createOrder();

        orderRepository.insert(original);

        List<Integer> lineNumbers =
                jdbcTemplate.queryForList(
                        """
                                SELECT line_number
                                FROM order_items
                                WHERE order_id = ?
                                ORDER BY line_number
                                """,
                        Integer.class,
                        original.getId()
                );

        assertEquals(
                List.of(0, 1, 2),
                lineNumbers
        );

        Order restored = orderRepository
                .findById(original.getId())
                .orElseThrow()
                .order();

        assertEquals(
                original.getItems(),
                restored.getItems()
        );
    }

    @Test
    void shouldInitializeVersionToZero() {

        Order order = createOrder();

        VersionedOrder inserted =
                orderRepository.insert(order);

        Long databaseVersion = jdbcTemplate.queryForObject(
                """
                        SELECT version
                        FROM orders
                        WHERE id = ?
                        """,
                Long.class,
                order.getId()
        );

        VersionedOrder restored = orderRepository
                .findById(order.getId())
                .orElseThrow();

        assertEquals(0L, inserted.version());
        assertEquals(0L, databaseVersion);
        assertEquals(0L, restored.version());
    }

    @Test
    void shouldReturnEmptyForNonexistentOrder() {

        assertTrue(
                orderRepository
                        .findById(UUID.randomUUID())
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectDuplicateOrderInsertion() {

        Order order = createOrder();

        orderRepository.insert(order);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> orderRepository.insert(order)
        );

        Long count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM orders
                        WHERE id = ?
                        """,
                Long.class,
                order.getId()
        );

        assertEquals(1L, count);
    }

    @Test
    void shouldExposeDomainItemsOutsideTransaction() {

        Order order = createOrder();

        orderRepository.insert(order);

        VersionedOrder result = orderRepository
                .findById(order.getId())
                .orElseThrow();

        assertFalse(
                TransactionSynchronizationManager
                        .isActualTransactionActive()
        );

        List<OrderItem> items =
                result.order().getItems();

        assertEquals(3, items.size());

        assertEquals(
                "Mechanical Keyboard",
                items.getFirst().productName()
        );

        assertThrows(
                UnsupportedOperationException.class,
                items::clear
        );
    }
}