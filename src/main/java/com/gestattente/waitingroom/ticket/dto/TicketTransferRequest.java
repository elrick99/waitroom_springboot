package com.gestattente.waitingroom.ticket.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record TicketTransferRequest(@NotNull UUID toServiceId, @Size(max = 255) String reason) {
}
