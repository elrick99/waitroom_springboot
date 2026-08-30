package com.gestattente.waitingroom.common.event;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * type : TICKET_CREATED, TICKET_CALLED, TICKET_RECALLED, TICKET_STARTED, TICKET_COMPLETED,
 * TICKET_CANCELLED, TICKET_NO_SHOW, TICKET_TRANSFERRED.
 */
public record TicketEvent(
        String type,
        UUID ticketId,
        String ticketNumber,
        UUID organizationId,
        UUID serviceId,
        UUID queueId,
        UUID counterId,
        TicketStatus status,
        TicketPriority priority,
        Instant timestamp) {
}
