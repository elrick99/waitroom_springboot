package com.gestattente.waitingroom.common.event;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.counter.entity.Counter;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Diffusion des événements temps réel sur les topics STOMP documentés :
 * /topic/organization/{organizationId}/display, /topic/queue/{queueId}, /topic/counter/{counterId}.
 * Distinct du module notification (SMS/e-mail/WhatsApp) : ce sont des événements de
 * synchronisation d'interface, pas des messages persistés destinés à un destinataire.
 */
@Component
@RequiredArgsConstructor
public class RealtimeEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final TicketRepository ticketRepository;

    public void publishTicketEvent(String type, Ticket ticket) {
        TicketEvent event = new TicketEvent(
                type,
                ticket.getId(),
                ticket.getTicketNumber(),
                ticket.getOrganizationId(),
                ticket.getServiceId(),
                ticket.getQueueId(),
                ticket.getCounterId(),
                ticket.getStatus(),
                ticket.getPriority(),
                Instant.now());
        messagingTemplate.convertAndSend("/topic/queue/" + ticket.getQueueId(), event);
        messagingTemplate.convertAndSend("/topic/organization/" + ticket.getOrganizationId() + "/display", event);
        if (ticket.getCounterId() != null) {
            messagingTemplate.convertAndSend("/topic/counter/" + ticket.getCounterId(), event);
        }
    }

    public void publishQueueUpdated(UUID queueId, UUID organizationId) {
        long waitingCount = ticketRepository.countByQueueIdAndStatus(queueId, TicketStatus.WAITING);
        messagingTemplate.convertAndSend(
                "/topic/queue/" + queueId, new QueueUpdatedEvent(queueId, organizationId, waitingCount, Instant.now()));
    }

    public void publishCounterStatusChanged(Counter counter) {
        CounterStatusChangedEvent event = new CounterStatusChangedEvent(
                counter.getId(), counter.getOrganizationId(), counter.getStatus(), counter.getCurrentAgentId(), Instant.now());
        messagingTemplate.convertAndSend("/topic/counter/" + counter.getId(), event);
        messagingTemplate.convertAndSend("/topic/organization/" + counter.getOrganizationId() + "/display", event);
    }

    public void publishDisplayMessage(UUID organizationId, String message) {
        messagingTemplate.convertAndSend(
                "/topic/organization/" + organizationId + "/display", new DisplayMessageEvent(message, Instant.now()));
    }
}
