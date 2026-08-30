package com.gestattente.waitingroom.appointment.mapper;

import com.gestattente.waitingroom.appointment.dto.AppointmentCreateRequest;
import com.gestattente.waitingroom.appointment.dto.AppointmentResponse;
import com.gestattente.waitingroom.appointment.dto.AppointmentUpdateRequest;
import com.gestattente.waitingroom.appointment.entity.Appointment;
import com.gestattente.waitingroom.common.enums.AppointmentStatus;
import java.util.UUID;

public final class AppointmentMapper {

    private AppointmentMapper() {
    }

    public static Appointment toEntity(AppointmentCreateRequest request, UUID organizationId) {
        return Appointment.builder()
                .organizationId(organizationId)
                .serviceId(request.serviceId())
                .customerName(request.customerName())
                .customerPhone(request.customerPhone())
                .customerEmail(request.customerEmail())
                .scheduledAt(request.scheduledAt())
                .status(AppointmentStatus.SCHEDULED)
                .notes(request.notes())
                .build();
    }

    public static void updateEntity(Appointment entity, AppointmentUpdateRequest request) {
        entity.setCustomerName(request.customerName());
        entity.setCustomerPhone(request.customerPhone());
        entity.setCustomerEmail(request.customerEmail());
        entity.setScheduledAt(request.scheduledAt());
        entity.setNotes(request.notes());
    }

    public static AppointmentResponse toResponse(Appointment entity) {
        return new AppointmentResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getServiceId(),
                entity.getCustomerName(),
                entity.getCustomerPhone(),
                entity.getCustomerEmail(),
                entity.getScheduledAt(),
                entity.getStatus(),
                entity.getTicketId(),
                entity.getNotes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
