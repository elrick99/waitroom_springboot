package com.gestattente.waitingroom.audit.mapper;

import com.gestattente.waitingroom.audit.dto.AuditLogResponse;
import com.gestattente.waitingroom.audit.entity.AuditLog;

public final class AuditLogMapper {

    private AuditLogMapper() {
    }

    public static AuditLogResponse toResponse(AuditLog entity) {
        return new AuditLogResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getUserId(),
                entity.getAction(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getDescription(),
                entity.getIpAddress(),
                entity.getCreatedAt());
    }
}
