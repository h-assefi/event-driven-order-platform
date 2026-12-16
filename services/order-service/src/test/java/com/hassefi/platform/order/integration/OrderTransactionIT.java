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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderTransactionIT extends AbstractPostgresIntegrationTest {
    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant PAYMENT_TIME = NOW.plusSeconds(30);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setup() {
        jdbcTemplate.update("DELETE FROM orders");
        transactionTemplate = new TransactionTemplate(transactionManager);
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
                        )
                ),
                NOW
        );
    }

    private long countOrders() {
        return jdbcTemplate.queryForObject("select count(*) from orders", Long.class);
    }

    private long countOrderItems() {
        return jdbcTemplate.queryForObject("select count(*) from order_items", Long.class);
    }

    @Test
    void shouldCommitOrderAndItemsTogether() {
        Order order = createOrder();

        transactionTemplate.executeWithoutResult(status -> {
            orderRepository.insert(order);

            assertEquals(1L, countOrders());
            assertEquals(2L, countOrderItems());
        });

        assertEquals(1L, countOrders());
        assertEquals(2L, countOrderItems());
        assertTrue(
                orderRepository.findById(order.getId())
                        .isPresent()
        );
    }

    @Test
    void shouldRollbackOrderAndItemsTogether() {
        Order order = createOrder();

        transactionTemplate.executeWithoutResult(status -> {
            orderRepository.insert(order);

            assertEquals(1L, countOrders());
            assertEquals(2L, countOrderItems());

            status.setRollbackOnly();
        });

        assertEquals(0L, countOrders());
        assertEquals(0L, countOrderItems());

        assertTrue(
                orderRepository.findById(order.getId())
                        .isEmpty()
        );
    }

    @Test
    void shouldRollbackWhenRuntimeExceptionOccurs() {
        Order order = createOrder();

        assertThrows(IllegalStateException.class, () -> transactionTemplate.executeWithoutResult(status -> {
                    orderRepository.insert(order);

                    assertEquals(1L, countOrders());
                    assertEquals(2L, countOrderItems());

                    throw new IllegalStateException("Simulated business failure");
                })
        );

        assertEquals(0L, countOrders());
        assertEquals(0L, countOrderItems());
    }

    @Test
    void shouldCommitMultipleOrdersInSameTransaction() {
        Order firstOrder = createOrder();
        Order secondOrder = createOrder();
        transactionTemplate.executeWithoutResult(status -> {
            orderRepository.insert(firstOrder);
            orderRepository.insert(secondOrder);

            assertEquals(2L, countOrders());
            assertEquals(4L, countOrderItems());
        });

        assertEquals(2L, countOrders());
        assertEquals(4L, countOrderItems());
    }

    @Test
    void shouldRollbackMultipleOrdersInSameTransaction() {
        Order firstOrder = createOrder();
        Order secondOrder = createOrder();
        transactionTemplate.executeWithoutResult(status -> {
            orderRepository.insert(firstOrder);
            orderRepository.insert(secondOrder);

            assertEquals(2L, countOrders());
            assertEquals(4L, countOrderItems());

            status.setRollbackOnly();
        });

        assertEquals(0L, countOrders());
        assertEquals(0L, countOrderItems());
    }

    @Test
    void shouldRollbackStatusAndVersionUpdate() {
        VersionedOrder original = orderRepository.insert(createOrder());

        UUID orderId = original.order().getId();

        transactionTemplate.executeWithoutResult(status -> {
            VersionedOrder snapshot = orderRepository.findById(orderId)
                    .orElseThrow();

            snapshot.order().markAsPaid(PAYMENT_TIME);

            VersionedOrder updated = orderRepository.update(snapshot);

            assertEquals(1L, updated.version());

            String databaseStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM orders WHERE id = ?",
                    String.class,
                    orderId
            );

            Long databaseVersion = jdbcTemplate.queryForObject(
                    "SELECT version FROM orders WHERE id = ?",
                    Long.class,
                    orderId
            );

            assertEquals("PAID", databaseStatus);
            assertEquals(1L, databaseVersion);

            status.setRollbackOnly();
        });

        VersionedOrder restored = orderRepository
                .findById(orderId)
                .orElseThrow();

        assertAll(
                () -> assertEquals(
                        OrderStatus.PENDING_PAYMENT,
                        restored.order().getStatus()
                ),
                () -> assertEquals(
                        0L,
                        restored.version()
                ),
                () -> assertEquals(
                        NOW,
                        restored.order().getUpdatedAt()
                ),
                () -> assertEquals(1L, countOrders()),
                () -> assertEquals(2L, countOrderItems())
        );
    }

    @Test
    void shouldRollbackNewOrderAndExistingOrderUpdateTogether() {

        VersionedOrder existing = orderRepository.insert(createOrder());

        UUID existingOrderId = existing.order().getId();

        Order newOrder = createOrder();

        transactionTemplate.executeWithoutResult(status -> {
            VersionedOrder snapshot = orderRepository.findById(existingOrderId)
                    .orElseThrow();

            snapshot.order().markAsPaid(PAYMENT_TIME);

            orderRepository.update(snapshot);
            orderRepository.insert(newOrder);

            assertEquals(2L, countOrders());
            assertEquals(4L, countOrderItems());

            status.setRollbackOnly();
        });

        VersionedOrder restored = orderRepository
                .findById(existingOrderId)
                .orElseThrow();

        assertAll(() -> assertEquals(
                        OrderStatus.PENDING_PAYMENT,
                        restored.order().getStatus()
                ), () -> assertEquals(0L, restored.version()),
                () -> assertEquals(
                        NOW,
                        restored.order().getUpdatedAt()
                ),
                () -> assertTrue(
                        orderRepository.findById(newOrder.getId())
                                .isEmpty()
                ),
                () -> assertEquals(1L, countOrders()),
                () -> assertEquals(2L, countOrderItems()
                )
        );
    }
}
