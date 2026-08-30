package com.gestattente.waitingroom.common.event;

import com.gestattente.waitingroom.common.enums.CounterStatus;
import java.time.Instant;
import java.util.UUID;

public record CounterStatusChangedEvent(
        String type, UUID counterId, UUID organizationId, CounterStatus status, UUID currentAgentId, Instant timestamp) {

    public CounterStatusChangedEvent(UUID counterId, UUID organizationId, CounterStatus status, UUID currentAgentId, Instant timestamp) {
        this("COUNTER_STATUS_CHANGED", counterId, organizationId, status, currentAgentId, timestamp);
    }
}
