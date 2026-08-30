package com.gestattente.waitingroom.service.dto;

import com.gestattente.waitingroom.common.enums.ServiceStatus;
import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import java.time.Instant;
import java.util.UUID;

public record ServiceResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String description,
        String prefix,
        ServiceStatus status,
        boolean priorityEnabled,
        int priorityRatio,
        int estimatedServiceTime,
        TicketResetStrategy ticketResetStrategy,
        int ticketStartNumber,
        int ticketNumberPadding,
        Integer noShowTimeoutSeconds,
        Instant createdAt,
        Instant updatedAt) {
}
