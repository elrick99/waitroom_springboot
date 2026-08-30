package com.gestattente.waitingroom.ticket.mapper;

import com.gestattente.waitingroom.ticket.dto.TicketResponse;
import com.gestattente.waitingroom.ticket.dto.TicketStatusResponse;
import com.gestattente.waitingroom.ticket.entity.Ticket;

public final class TicketMapper {

    private TicketMapper() {
    }

    public static TicketResponse toResponse(Ticket entity) {
        return new TicketResponse(
                entity.getId(),
                entity.getTicketNumber(),
                entity.getOrganizationId(),
                entity.getServiceId(),
                entity.getQueueId(),
                entity.getCounterId(),
                entity.getCustomerName(),
                entity.getCustomerPhone(),
                entity.getPriority(),
                entity.getStatus(),
                entity.getPosition(),
                entity.getAppointmentId(),
                entity.getServedBy(),
                entity.getCreatedAt(),
                entity.getCalledAt(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getCancelledAt());
    }

    public static TicketStatusResponse toStatusResponse(Ticket entity, int peopleAhead, int estimatedWaitMinutes) {
        return new TicketStatusResponse(
                entity.getId(),
                entity.getTicketNumber(),
                entity.getStatus(),
                entity.getPosition(),
                peopleAhead,
                estimatedWaitMinutes);
    }
}
