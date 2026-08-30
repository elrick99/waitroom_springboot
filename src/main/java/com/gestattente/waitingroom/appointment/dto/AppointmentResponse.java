package com.gestattente.waitingroom.appointment.dto;

import com.gestattente.waitingroom.common.enums.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        UUID organizationId,
        UUID serviceId,
        String customerName,
        String customerPhone,
        String customerEmail,
        Instant scheduledAt,
        AppointmentStatus status,
        UUID ticketId,
        String notes,
        Instant createdAt,
        Instant updatedAt) {
}
