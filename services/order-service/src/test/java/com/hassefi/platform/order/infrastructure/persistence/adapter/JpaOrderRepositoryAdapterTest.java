package com.hassefi.platform.order.infrastructure.persistence.adapter;

import com.hassefi.platform.order.domain.exception.ConcurrentOrderModificationException;
import com.hassefi.platform.order.domain.exception.OrderNotFoundException;
import com.hassefi.platform.order.domain.model.Money;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderItem;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderJpaEntity;
import com.hassefi.platform.order.infrastructure.persistence.mapper.OrderMapper;
import com.hassefi.platform.order.infrastructure.persistence.repository.SpringDataOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JpaOrderRepositoryAdapterTest {

    private static final Currency EUR =
            Currency.getInstance("EUR");

    private static final Instant NOW =
            Instant.parse("2026-01-01T10:00:00Z");

    private SpringDataOrderRepository repository;

    private JpaOrderRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(SpringDataOrderRepository.class);

        adapter = new JpaOrderRepositoryAdapter(repository);
    }

    private Order createOrder() {
        return Order.create(
                UUID.randomUUID(),
                "customer@example.com",
                EUR,
                List.of(
                        new OrderItem(
                                UUID.randomUUID(),
                                "Keyboard",
                                2,
                                new Money(2500, EUR)
                        )
                ),
                NOW
        );
    }

    private OrderJpaEntity createPersistedEntity(
            Order order,
            long version
    ) {
        var entity = OrderMapper.toNewEntity(order);

        ReflectionTestUtils.setField(
                entity,
                "version",
                version
        );

        return entity;
    }

    @Test
    void shouldInsertNewOrder() {

        var order = createOrder();

        when(repository.saveAndFlush(
                any(OrderJpaEntity.class)
        )).thenAnswer(invocation -> {

            OrderJpaEntity entity =
                    invocation.getArgument(0);

            ReflectionTestUtils.setField(
                    entity,
                    "version",
                    0L
            );

            return entity;
        });

        var result = adapter.insert(order);

        assertEquals(order.getId(), result.order().getId());
        assertEquals(0L, result.version());

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                result.order().getStatus()
        );

        verify(repository).saveAndFlush(
                any(OrderJpaEntity.class)
        );
    }

    @Test
    void shouldFindExistingOrder() {

        var order = createOrder();

        var entity = createPersistedEntity(order, 3L);

        when(repository.findById(order.getId()))
                .thenReturn(Optional.of(entity));

        var result = adapter.findById(order.getId())
                .orElseThrow();

        assertEquals(order.getId(), result.order().getId());
        assertEquals(order.getItems(), result.order().getItems());
        assertEquals(3L, result.version());
    }

    @Test
    void shouldReturnEmptyWhenOrderDoesNotExist() {

        var id = UUID.randomUUID();

        when(repository.findById(id))
                .thenReturn(Optional.empty());

        assertTrue(adapter.findById(id).isEmpty());
    }

    @Test
    void shouldUpdateManagedEntity() {

        var order = createOrder();

        var entity = createPersistedEntity(order, 0L);

        when(repository.findById(order.getId()))
                .thenReturn(Optional.of(entity));

        doAnswer(invocation -> {

            ReflectionTestUtils.setField(
                    entity,
                    "version",
                    1L
            );

            return null;

        }).when(repository).flush();

        order.markAsPaid(NOW.plusSeconds(10));

        var result = adapter.update(
                new VersionedOrder(order, 0L)
        );

        assertEquals(
                OrderStatus.PAID,
                entity.getStatus()
        );

        assertEquals(
                OrderStatus.PAID,
                result.order().getStatus()
        );

        assertEquals(1L, result.version());

        verify(repository).flush();

        verify(repository, never())
                .save(any(OrderJpaEntity.class));
    }

    @Test
    void shouldRejectStaleSnapshot() {

        var order = createOrder();

        var entity = createPersistedEntity(order, 1L);

        entity.updateState(
                OrderStatus.PAID,
                NOW.plusSeconds(10)
        );

        when(repository.findById(order.getId()))
                .thenReturn(Optional.of(entity));

        order.markAsPaymentFailed(
                NOW.plusSeconds(20)
        );

        assertThrows(
                ConcurrentOrderModificationException.class,
                () -> adapter.update(
                        new VersionedOrder(order, 0L)
                )
        );

        assertEquals(
                OrderStatus.PAID,
                entity.getStatus()
        );

        verify(repository, never()).flush();
    }

    @Test
    void shouldTranslateOptimisticLockingFailure() {

        var order = createOrder();

        var entity = createPersistedEntity(order, 0L);

        when(repository.findById(order.getId()))
                .thenReturn(Optional.of(entity));

        doThrow(
                new OptimisticLockingFailureException(
                        "Concurrent update"
                )
        ).when(repository).flush();

        order.markAsPaid(NOW.plusSeconds(10));

        var exception = assertThrows(
                ConcurrentOrderModificationException.class,
                () -> adapter.update(
                        new VersionedOrder(order, 0L)
                )
        );

        assertInstanceOf(
                OptimisticLockingFailureException.class,
                exception.getCause()
        );
    }

    @Test
    void shouldRejectUpdateForMissingOrder() {

        var order = createOrder();

        when(repository.findById(order.getId()))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderNotFoundException.class,
                () -> adapter.update(
                        new VersionedOrder(order, 0L)
                )
        );

        verify(repository, never()).flush();
    }

    @Test
    void shouldRejectNegativeVersion() {

        var order = createOrder();

        assertThrows(
                IllegalArgumentException.class,
                () -> new VersionedOrder(order, -1L)
        );
    }

    @Test
    void shouldRejectIllegalTransitionWithMatchingVersion() {

        var order = createOrder();

        var entity = createPersistedEntity(order, 1L);

        entity.updateState(
                OrderStatus.PAID,
                NOW.plusSeconds(10)
        );

        when(repository.findById(order.getId()))
                .thenReturn(Optional.of(entity));

        order.markAsPaymentFailed(
                NOW.plusSeconds(20)
        );

        assertThrows(
                com.hassefi.platform.order.domain.exception
                        .InvalidOrderStateException.class,
                () -> adapter.update(
                        new VersionedOrder(order, 1L)
                )
        );

        verify(repository, never()).flush();

        assertEquals(
                OrderStatus.PAID,
                entity.getStatus()
        );
    }
}