package com.hassefi.platform.order.domain.exception;

import java.util.UUID;

public class ConcurrentOrderModificationException extends RuntimeException {
    public ConcurrentOrderModificationException(
            UUID orderId,
            long expectedVersion,
            long actualVersion
    ) {
        super(
                "Concurrent modification of order %s: expected version %d but found %d"
                        .formatted(orderId, expectedVersion, actualVersion));
    }

    public ConcurrentOrderModificationException(
            UUID orderId,
            Throwable cause
    ) {
        super(
                "Concurrent modification of order " + orderId,
                cause
        );
    }
}
