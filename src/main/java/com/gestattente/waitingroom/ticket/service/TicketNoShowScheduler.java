package com.gestattente.waitingroom.ticket.service;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Bascule automatiquement en NO_SHOW les tickets CALLED depuis trop longtemps, par service (délai configurable). */
@Slf4j
@Component
@RequiredArgsConstructor
public class TicketNoShowScheduler {

    private final ServiceOfferingRepository serviceOfferingRepository;
    private final TicketRepository ticketRepository;
    private final TicketService ticketService;

    @Scheduled(fixedDelayString = "${app.ticket.no-show-check-interval-ms:30000}")
    @Transactional
    public void checkNoShows() {
        List<ServiceOffering> configuredServices = serviceOfferingRepository.findByNoShowTimeoutSecondsIsNotNull();
        for (ServiceOffering service : configuredServices) {
            Instant cutoff = Instant.now().minusSeconds(service.getNoShowTimeoutSeconds());
            List<Ticket> stale = ticketRepository.lockCalledBeforeForService(service.getId(), TicketStatus.CALLED, cutoff);
            for (Ticket ticket : stale) {
                try {
                    ticketService.markNoShow(ticket.getId(), null);
                } catch (RuntimeException e) {
                    log.warn("Échec du passage en NO_SHOW automatique du ticket {} : {}", ticket.getId(), e.getMessage());
                }
            }
        }
    }
}
