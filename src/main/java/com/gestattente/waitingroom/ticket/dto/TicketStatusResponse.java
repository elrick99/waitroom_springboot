package com.gestattente.waitingroom.ticket.dto;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import java.util.UUID;

/** Vue client-facing : "Numéro A-025, position 4, 3 personnes devant, ~15 min". */
public record TicketStatusResponse(
        UUID id,
        String ticketNumber,
        TicketStatus status,
        Integer position,
        int peopleAhead,
        int estimatedWaitMinutes) {
}
