package com.hassefi.platform.order.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

final class ApplicationTime {

    private ApplicationTime() {
    }

    static Instant now(Clock clock) {
        return clock.instant()
                .truncatedTo(ChronoUnit.MICROS);
    }
}
