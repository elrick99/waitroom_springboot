package com.gestattente.waitingroom.ticket.service;

import com.gestattente.waitingroom.organization.entity.Organization;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.ticket.entity.TicketSequence;
import com.gestattente.waitingroom.ticket.repository.TicketSequenceRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Génération thread-safe des numéros de ticket : verrou de ligne (SELECT ... FOR UPDATE)
 * sur le compteur du service/période, jamais de séquence PostgreSQL native (incompatible
 * avec la remise à zéro quotidienne/mensuelle par service en multi-tenant).
 */
@Service
@RequiredArgsConstructor
public class TicketNumberGeneratorService {

    private final TicketSequenceRepository ticketSequenceRepository;

    @Transactional
    public String generateNext(ServiceOffering service, Organization organization) {
        String periodKey = computePeriodKey(service, organization);
        int initialLastNumber = service.getTicketStartNumber() - 1;

        ticketSequenceRepository.ensureExists(service.getOrganizationId(), service.getId(), periodKey, initialLastNumber);
        TicketSequence sequence = ticketSequenceRepository.lockByServiceIdAndPeriodKey(service.getId(), periodKey)
                .orElseThrow(() -> new IllegalStateException("Séquence de tickets introuvable pour le service " + service.getId()));

        int next = sequence.getLastNumber() + 1;
        sequence.setLastNumber(next);
        ticketSequenceRepository.save(sequence);

        return service.getPrefix() + "-" + String.format("%0" + service.getTicketNumberPadding() + "d", next);
    }

    private String computePeriodKey(ServiceOffering service, Organization organization) {
        ZoneId zone = ZoneId.of(organization.getTimezone() != null ? organization.getTimezone() : "UTC");
        LocalDate today = LocalDate.now(zone);
        return switch (service.getTicketResetStrategy()) {
            case DAILY -> today.toString();
            case MONTHLY -> String.format("%04d-%02d", today.getYear(), today.getMonthValue());
            case NONE -> "ALL";
        };
    }
}
