package com.gestattente.waitingroom.ticket.dto;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Création manuelle d'un ticket (borne, réceptionniste). priority est optionnelle (défaut NORMAL). */
public record TicketCreateRequest(
        @NotNull UUID serviceId,
        @Size(max = 150) String customerName,
        @Size(max = 30) String customerPhone,
        TicketPriority priority) {
}
