package com.hassefi.platform.order.integration;

import com.hassefi.platform.order.domain.exception.ConcurrentOrderModificationException;
import com.hassefi.platform.order.domain.exception.InvalidOrderStateException;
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

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderOptimisticLockingIT
        extends AbstractPostgresIntegrationTest {

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Instant NOW =
            Instant.parse("2026-01-01T10:00:00Z");

    private static final Instant PAYMENT_TIME =
            NOW.plusSeconds(30);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM orders");
    }

    private VersionedOrder createPersistedOrder() {

        Order order = Order.create(
                UUID.randomUUID(),
                "customer@example.com",
                EUR,
                List.of(
                        new OrderItem(
                                UUID.randomUUID(),
                                "Mechanical Keyboard",
                                2,
                                new Money(4999, EUR)
                        )
                ),
                NOW
        );

        return orderRepository.insert(order);
    }

    @Test
    void shouldPersistPaidStatus() {

        VersionedOrder snapshot =
                createPersistedOrder();

        snapshot.order().markAsPaid(PAYMENT_TIME);

        VersionedOrder updated =
                orderRepository.update(snapshot);

        VersionedOrder restored = orderRepository
                .findById(snapshot.order().getId())
                .orElseThrow();

        assertAll(
                () -> assertEquals(
                        OrderStatus.PAID,
                        updated.order().getStatus()
                ),
                () -> assertEquals(
                        OrderStatus.PAID,
                        restored.order().getStatus()
                ),
                () -> assertEquals(
                        PAYMENT_TIME,
                        restored.order().getUpdatedAt()
                )
        );
    }

    @Test
    void shouldPersistPaymentFailedStatus() {

        VersionedOrder snapshot =
                createPersistedOrder();

        snapshot.order()
                .markAsPaymentFailed(PAYMENT_TIME);

        orderRepository.update(snapshot);

        VersionedOrder restored = orderRepository
                .findById(snapshot.order().getId())
                .orElseThrow();

        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                restored.order().getStatus()
        );

        assertEquals(
                PAYMENT_TIME,
                restored.order().getUpdatedAt()
        );
    }

    @Test
    void shouldIncrementVersionAfterUpdate() {

        VersionedOrder snapshot =
                createPersistedOrder();

        assertEquals(0L, snapshot.version());

        snapshot.order().markAsPaid(PAYMENT_TIME);

        VersionedOrder updated =
                orderRepository.update(snapshot);

        Long databaseVersion = jdbcTemplate.queryForObject(
                """
                        SELECT version
                        FROM orders
                        WHERE id = ?
                        """,
                Long.class,
                snapshot.order().getId()
        );

        assertEquals(1L, updated.version());
        assertEquals(1L, databaseVersion);
    }

    @Test
    void shouldRejectStaleAggregateSnapshot() {

        UUID orderId = createPersistedOrder()
                .order()
                .getId();

        VersionedOrder firstSnapshot = orderRepository
                .findById(orderId)
                .orElseThrow();

        VersionedOrder secondSnapshot = orderRepository
                .findById(orderId)
                .orElseThrow();

        assertEquals(0L, firstSnapshot.version());
        assertEquals(0L, secondSnapshot.version());

        firstSnapshot.order().markAsPaid(PAYMENT_TIME);

        orderRepository.update(firstSnapshot);

        secondSnapshot.order()
                .markAsPaymentFailed(
                        PAYMENT_TIME.plusSeconds(1)
                );

        assertThrows(
                ConcurrentOrderModificationException.class,
                () -> orderRepository.update(secondSnapshot)
        );

        VersionedOrder restored = orderRepository
                .findById(orderId)
                .orElseThrow();

        assertEquals(
                OrderStatus.PAID,
                restored.order().getStatus()
        );

        assertEquals(1L, restored.version());

        assertEquals(
                PAYMENT_TIME,
                restored.order().getUpdatedAt()
        );
    }

    @Test
    void shouldRejectReusingOldVersionAfterUpdate() {

        VersionedOrder original =
                createPersistedOrder();

        original.order().markAsPaid(PAYMENT_TIME);

        VersionedOrder updated =
                orderRepository.update(original);

        assertEquals(0L, original.version());
        assertEquals(1L, updated.version());

        assertThrows(
                ConcurrentOrderModificationException.class,
                () -> orderRepository.update(original)
        );
    }

    @Test
    void shouldPreserveImmutableAggregateFields() {

        VersionedOrder snapshot =
                createPersistedOrder();

        Order original = snapshot.order();

        original.markAsPaid(PAYMENT_TIME);

        orderRepository.update(snapshot);

        Order restored = orderRepository
                .findById(original.getId())
                .orElseThrow()
                .order();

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
                        original.getTotalAmount(),
                        restored.getTotalAmount()
                ),
                () -> assertEquals(
                        original.getItems(),
                        restored.getItems()
                ),
                () -> assertEquals(
                        original.getCreatedAt(),
                        restored.getCreatedAt()
                )
        );
    }

    @Test
    void shouldPreserveTerminalStateAfterReload() {

        VersionedOrder snapshot =
                createPersistedOrder();

        snapshot.order().markAsPaid(PAYMENT_TIME);

        orderRepository.update(snapshot);

        VersionedOrder restored = orderRepository
                .findById(snapshot.order().getId())
                .orElseThrow();

        assertThrows(
                InvalidOrderStateException.class,
                () -> restored.order()
                        .markAsPaymentFailed(
                                PAYMENT_TIME.plusSeconds(1)
                        )
        );

        assertEquals(
                OrderStatus.PAID,
                restored.order().getStatus()
        );

        assertEquals(1L, restored.version());
    }

    @Test
    void shouldNotIncrementVersionWhenStateIsUnchanged() {

        VersionedOrder snapshot =
                createPersistedOrder();

        VersionedOrder updated =
                orderRepository.update(snapshot);

        VersionedOrder restored = orderRepository
                .findById(snapshot.order().getId())
                .orElseThrow();

        assertEquals(0L, updated.version());
        assertEquals(0L, restored.version());

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                restored.order().getStatus()
        );
    }
}