package com.hassefi.platform.order.infrastructure.persistence.adapter;

import com.hassefi.platform.order.domain.exception.ConcurrentOrderModificationException;
import com.hassefi.platform.order.domain.exception.OrderNotFoundException;
import com.hassefi.platform.order.domain.model.Order;
import com.hassefi.platform.order.domain.model.OrderStatus;
import com.hassefi.platform.order.domain.repository.OrderRepository;
import com.hassefi.platform.order.domain.repository.VersionedOrder;
import com.hassefi.platform.order.infrastructure.persistence.entity.OrderJpaEntity;
import com.hassefi.platform.order.infrastructure.persistence.mapper.OrderMapper;
import com.hassefi.platform.order.infrastructure.persistence.repository.SpringDataOrderRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaOrderRepositoryAdapter implements OrderRepository {
    private final SpringDataOrderRepository repository;

    public JpaOrderRepositoryAdapter(SpringDataOrderRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public VersionedOrder insert(Order order) {

        Objects.requireNonNull(order, "Order is required");

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException(
                    "A new order must have PENDING_PAYMENT status"
            );
        }

        OrderJpaEntity entity =
                OrderMapper.toNewEntity(order);

        OrderJpaEntity savedEntity =
                repository.saveAndFlush(entity);

        return toVersionedOrder(savedEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionedOrder> findById(UUID orderId) {
        Objects.requireNonNull(orderId, "Order ID is required");

        return repository.findById(orderId)
                .map(this::toVersionedOrder);
    }

    @Override
    @Transactional
    public VersionedOrder update(VersionedOrder versionedOrder) {
        Objects.requireNonNull(versionedOrder, "Versioned order is required");

        Order order = versionedOrder.order();

        OrderJpaEntity entity = repository
                .findById(order.getId())
                .orElseThrow(
                        () -> new OrderNotFoundException(order.getId())
                );

        long actualVersion = entity.getVersion();

        if (actualVersion != versionedOrder.version()) {
            throw new ConcurrentOrderModificationException(
                    order.getId(),
                    versionedOrder.version(),
                    actualVersion
            );
        }

        validateAndApplyTransition(order, entity);

        try {
            repository.flush();
        } catch (OptimisticLockingFailureException exception) {
            throw new ConcurrentOrderModificationException(
                    order.getId(),
                    exception
            );
        }

        return toVersionedOrder(entity);
    }

    private void validateAndApplyTransition(Order requestedOrder, OrderJpaEntity entity) {
        Order persistedOrder = OrderMapper.toDomain(entity);

        validateImmutableAttributes(
                requestedOrder,
                persistedOrder
        );

        if (requestedOrder.getStatus() == persistedOrder.getStatus()) {
            if (!requestedOrder.getUpdatedAt().equals(persistedOrder.getUpdatedAt())) {
                throw new IllegalArgumentException(
                        "Timestamp cannot change without a state transition"
                );
            }
            return;
        }

        switch (requestedOrder.getStatus()) {
            case PAID -> persistedOrder.markAsPaid(
                    requestedOrder.getUpdatedAt()
            );
            case PAYMENT_FAILED -> persistedOrder.markAsPaymentFailed(
                    requestedOrder.getUpdatedAt()
            );
            case PENDING_PAYMENT -> throw new IllegalArgumentException(
                    "Cannot return an order to PENDING_PAYMENT"
            );

        }

        entity.updateState(
                persistedOrder.getStatus(),
                requestedOrder.getUpdatedAt()
        );
    }

    private void validateImmutableAttributes(Order requested, Order persisted) {
        boolean unchanged = requested.getId().equals(persisted.getId())
                && requested.getCustomerId().equals(persisted.getCustomerId())
                && requested.getCustomerEmail().equals(persisted.getCustomerEmail())
                && requested.getItems().equals(persisted.getItems())
                && requested.getTotalAmount().equals(persisted.getTotalAmount())
                && requested.getCreatedAt().equals(persisted.getCreatedAt());

        if (!unchanged) {
            throw new IllegalArgumentException(
                    "Immutable order attributes cannot be modified"
            );
        }
    }

    private VersionedOrder toVersionedOrder(
            OrderJpaEntity entity
    ) {
        return new VersionedOrder(
                OrderMapper.toDomain(entity),
                entity.getVersion()
        );
    }
}
