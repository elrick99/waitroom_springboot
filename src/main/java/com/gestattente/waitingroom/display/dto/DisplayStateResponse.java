package com.gestattente.waitingroom.display.dto;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Snapshot consommé par un écran d'affichage : appels en cours, historique récent, files en attente. */
public record DisplayStateResponse(
        UUID displayId,
        Instant generatedAt,
        List<CalledTicketView> currentlyServing,
        List<CalledTicketView> recentlyCalled,
        List<WaitingQueueSummary> waitingQueues) {

    public record CalledTicketView(
            String ticketNumber,
            UUID serviceId,
            String serviceName,
            UUID counterId,
            String counterName,
            TicketPriority priority,
            Instant calledAt) {
    }

    public record WaitingQueueSummary(UUID serviceId, String serviceName, long waitingCount) {
    }
}
