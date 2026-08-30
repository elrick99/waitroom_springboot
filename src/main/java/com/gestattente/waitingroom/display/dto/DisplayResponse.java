package com.gestattente.waitingroom.display.dto;

import com.gestattente.waitingroom.common.enums.DisplayStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DisplayResponse(
        UUID id,
        UUID organizationId,
        String name,
        String location,
        DisplayStatus status,
        List<UUID> serviceIds,
        Instant lastPingAt,
        Instant createdAt,
        Instant updatedAt) {
}
