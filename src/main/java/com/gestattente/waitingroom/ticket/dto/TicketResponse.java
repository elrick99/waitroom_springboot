package com.gestattente.waitingroom.ticket.dto;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import java.time.Instant;
import java.util.UUID;

public record TicketResponse(
        UUID id,
        String ticketNumber,
        UUID organizationId,
        UUID serviceId,
        UUID queueId,
        UUID counterId,
        String customerName,
        String customerPhone,
        TicketPriority priority,
        TicketStatus status,
        Integer position,
        UUID appointmentId,
        UUID servedBy,
        Instant createdAt,
        Instant calledAt,
        Instant startedAt,
        Instant completedAt,
        Instant cancelledAt) {
}
