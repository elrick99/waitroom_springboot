package com.gestattente.waitingroom.counter.dto;

import com.gestattente.waitingroom.common.enums.CounterStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CounterResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        CounterStatus status,
        UUID currentAgentId,
        List<UUID> serviceIds,
        Instant createdAt,
        Instant updatedAt) {
}
