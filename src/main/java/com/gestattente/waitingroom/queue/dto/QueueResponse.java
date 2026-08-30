package com.gestattente.waitingroom.queue.dto;

import com.gestattente.waitingroom.common.enums.QueueStatus;
import java.time.Instant;
import java.util.UUID;

public record QueueResponse(
        UUID id,
        UUID organizationId,
        UUID serviceId,
        QueueStatus status,
        Instant createdAt,
        Instant updatedAt) {
}
