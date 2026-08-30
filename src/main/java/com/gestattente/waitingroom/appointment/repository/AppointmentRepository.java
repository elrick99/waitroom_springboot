package com.gestattente.waitingroom.appointment.repository;

import com.gestattente.waitingroom.appointment.entity.Appointment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AppointmentRepository
        extends JpaRepository<Appointment, UUID>, JpaSpecificationExecutor<Appointment> {

    Optional<Appointment> findByTicketId(UUID ticketId);

    List<Appointment> findByOrganizationIdAndServiceIdAndScheduledAtBetween(
            UUID organizationId, UUID serviceId, Instant from, Instant to);
}
