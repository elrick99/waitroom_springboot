package com.gestattente.waitingroom.ticket.service;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique de sélection du prochain ticket, centralisée ici (jamais dans un Controller) :
 * 1. un ticket URGENT est toujours prioritaire (FIFO parmi les urgents) ;
 * 2. sinon, un ticket PRIORITY "dû" (ratio de tickets NORMAL déjà servis atteint depuis le
 *    dernier PRIORITY appelé sur son service) passe devant ;
 * 3. sinon, FIFO global tous services confondus parmi les tickets compatibles avec le guichet.
 */
@Service
@RequiredArgsConstructor
public class NextTicketSelectorService {

    private final TicketRepository ticketRepository;

    @Transactional
    public Optional<Ticket> selectNext(List<UUID> serviceIds, Map<UUID, ServiceOffering> servicesById) {
        List<Ticket> urgent = ticketRepository.lockOldestWaitingByPriority(
                serviceIds, TicketStatus.WAITING, TicketPriority.URGENT, PageRequest.of(0, 1));
        if (!urgent.isEmpty()) {
            return Optional.of(urgent.get(0));
        }

        UUID dueServiceId = findServiceWithDuePriority(serviceIds, servicesById);
        if (dueServiceId != null) {
            List<Ticket> priority = ticketRepository.lockOldestWaitingByPriority(
                    List.of(dueServiceId), TicketStatus.WAITING, TicketPriority.PRIORITY, PageRequest.of(0, 1));
            if (!priority.isEmpty()) {
                return Optional.of(priority.get(0));
            }
        }

        List<Ticket> next = ticketRepository.lockNextEligible(serviceIds, TicketStatus.WAITING, PageRequest.of(0, 1));
        return next.isEmpty() ? Optional.empty() : Optional.of(next.get(0));
    }

    private UUID findServiceWithDuePriority(List<UUID> serviceIds, Map<UUID, ServiceOffering> servicesById) {
        UUID chosen = null;
        Instant chosenLastPriorityCalledAt = null;

        for (UUID serviceId : serviceIds) {
            ServiceOffering service = servicesById.get(serviceId);
            if (service == null || !Boolean.TRUE.equals(service.getPriorityEnabled())) {
                continue;
            }
            if (!ticketRepository.existsByServiceIdAndStatusAndPriority(serviceId, TicketStatus.WAITING, TicketPriority.PRIORITY)) {
                continue;
            }
            Instant lastPriorityCalledAt = ticketRepository
                    .findTopByServiceIdAndPriorityAndCalledAtIsNotNullOrderByCalledAtDesc(serviceId, TicketPriority.PRIORITY)
                    .map(Ticket::getCalledAt)
                    .orElse(Instant.EPOCH);
            long normalServedSince = ticketRepository.countByServiceIdAndPriorityAndCalledAtAfter(
                    serviceId, TicketPriority.NORMAL, lastPriorityCalledAt);

            if (normalServedSince >= service.getPriorityRatio()
                    && (chosen == null || lastPriorityCalledAt.isBefore(chosenLastPriorityCalledAt))) {
                chosen = serviceId;
                chosenLastPriorityCalledAt = lastPriorityCalledAt;
            }
        }
        return chosen;
    }
}
