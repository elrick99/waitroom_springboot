package com.gestattente.waitingroom.appointment.service;

import com.gestattente.waitingroom.appointment.dto.AppointmentCreateRequest;
import com.gestattente.waitingroom.appointment.dto.AppointmentResponse;
import com.gestattente.waitingroom.appointment.dto.AppointmentUpdateRequest;
import com.gestattente.waitingroom.appointment.entity.Appointment;
import com.gestattente.waitingroom.appointment.mapper.AppointmentMapper;
import com.gestattente.waitingroom.appointment.repository.AppointmentRepository;
import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.AppointmentStatus;
import com.gestattente.waitingroom.common.exception.InvalidTicketStateException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.service.TicketService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final TicketService ticketService;
    private final AuditLogService auditLogService;

    public AppointmentResponse create(UUID organizationId, UUID actingUserId, AppointmentCreateRequest request) {
        Appointment saved = appointmentRepository.save(AppointmentMapper.toEntity(request, organizationId));
        auditLogService.record(organizationId, actingUserId, "APPOINTMENT_CREATED", "Appointment", saved.getId(),
                "Rendez-vous créé pour " + saved.getCustomerName());
        return AppointmentMapper.toResponse(saved);
    }

    public AppointmentResponse update(UUID id, UUID actingUserId, AppointmentUpdateRequest request) {
        Appointment entity = getEntity(id);
        AppointmentMapper.updateEntity(entity, request);
        Appointment saved = appointmentRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "APPOINTMENT_UPDATED", "Appointment", id, null);
        return AppointmentMapper.toResponse(saved);
    }

    public AppointmentResponse confirm(UUID id, UUID actingUserId) {
        return updateStatus(id, actingUserId, AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED, "APPOINTMENT_CONFIRMED");
    }

    public AppointmentResponse cancel(UUID id, UUID actingUserId) {
        Appointment entity = getEntity(id);
        entity.setStatus(AppointmentStatus.CANCELLED);
        Appointment saved = appointmentRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "APPOINTMENT_CANCELLED", "Appointment", id, null);
        return AppointmentMapper.toResponse(saved);
    }

    public AppointmentResponse markNoShow(UUID id, UUID actingUserId) {
        return updateStatus(id, actingUserId, AppointmentStatus.CONFIRMED, AppointmentStatus.NO_SHOW, "APPOINTMENT_NO_SHOW");
    }

    /** Arrivée du client : génère un ticket dans la file du service et lie le rendez-vous à ce ticket. */
    public AppointmentResponse checkIn(UUID id, UUID actingUserId) {
        Appointment entity = getEntity(id);
        if (entity.getStatus() != AppointmentStatus.SCHEDULED && entity.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new InvalidTicketStateException("Ce rendez-vous ne peut plus être enregistré comme arrivé");
        }
        Ticket ticket = ticketService.createFromAppointment(
                entity.getOrganizationId(), entity.getId(), entity.getServiceId(), entity.getCustomerName(), entity.getCustomerPhone());
        entity.setStatus(AppointmentStatus.ARRIVED);
        entity.setTicketId(ticket.getId());
        Appointment saved = appointmentRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "APPOINTMENT_CHECKED_IN", "Appointment", id,
                "Ticket " + ticket.getTicketNumber() + " généré à l'arrivée");
        return AppointmentMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(UUID id) {
        return AppointmentMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> list(UUID organizationId, UUID serviceId, AppointmentStatus status, Pageable pageable) {
        Specification<Appointment> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (serviceId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("serviceId"), serviceId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return appointmentRepository.findAll(spec, pageable).map(AppointmentMapper::toResponse);
    }

    private AppointmentResponse updateStatus(UUID id, UUID actingUserId, AppointmentStatus expected, AppointmentStatus next, String action) {
        Appointment entity = getEntity(id);
        if (entity.getStatus() != expected) {
            throw new InvalidTicketStateException("Transition de statut invalide : " + entity.getStatus() + " -> " + next);
        }
        entity.setStatus(next);
        Appointment saved = appointmentRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, action, "Appointment", id, null);
        return AppointmentMapper.toResponse(saved);
    }

    private Appointment getEntity(UUID id) {
        return appointmentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
    }
}
