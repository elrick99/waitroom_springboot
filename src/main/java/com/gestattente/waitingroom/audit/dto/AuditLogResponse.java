package com.gestattente.waitingroom.audit.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID organizationId,
        UUID userId,
        String action,
        String entityType,
        UUID entityId,
        String description,
        String ipAddress,
        Instant createdAt) {
}
