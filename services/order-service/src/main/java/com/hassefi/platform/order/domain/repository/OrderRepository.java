package com.hassefi.platform.order.domain.repository;

import com.hassefi.platform.order.domain.model.Order;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {
    VersionedOrder insert(Order order);

    Optional<VersionedOrder> findById(UUID orderId);

    VersionedOrder update(VersionedOrder versionedOrder);
}
