package com.gestattente.waitingroom.ticket.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.CounterStatus;
import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.event.RealtimeEventPublisher;
import com.gestattente.waitingroom.common.exception.QueueEmptyException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.common.exception.TicketAlreadyCalledException;
import com.gestattente.waitingroom.common.exception.UnauthorizedActionException;
import com.gestattente.waitingroom.counter.entity.Counter;
import com.gestattente.waitingroom.counter.repository.CounterRepository;
import com.gestattente.waitingroom.counter.repository.CounterServiceAssignmentRepository;
import com.gestattente.waitingroom.organization.entity.Organization;
import com.gestattente.waitingroom.organization.repository.OrganizationRepository;
import com.gestattente.waitingroom.queue.entity.Queue;
import com.gestattente.waitingroom.queue.repository.QueueRepository;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import com.gestattente.waitingroom.ticket.dto.TicketCreateRequest;
import com.gestattente.waitingroom.ticket.dto.TicketResponse;
import com.gestattente.waitingroom.ticket.dto.TicketStatusResponse;
import com.gestattente.waitingroom.ticket.dto.TicketTransferRequest;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.entity.TicketTransfer;
import com.gestattente.waitingroom.ticket.mapper.TicketMapper;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import com.gestattente.waitingroom.ticket.repository.TicketTransferRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrateur du cycle de vie du ticket. La sélection du prochain ticket est déléguée à
 * {@link NextTicketSelectorService}, la génération du numéro à {@link TicketNumberGeneratorService},
 * et la validité des transitions à {@link TicketStateMachine} — jamais de logique dupliquée ici.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketTransferRepository ticketTransferRepository;
    private final QueueRepository queueRepository;
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final OrganizationRepository organizationRepository;
    private final CounterRepository counterRepository;
    private final CounterServiceAssignmentRepository counterServiceAssignmentRepository;
    private final TicketNumberGeneratorService ticketNumberGeneratorService;
    private final NextTicketSelectorService nextTicketSelectorService;
    private final AuditLogService auditLogService;
    private final RealtimeEventPublisher realtimeEventPublisher;

    public TicketResponse createManual(UUID organizationId, UUID actingUserId, TicketCreateRequest request) {
        Ticket ticket = createTicket(
                organizationId, request.serviceId(), request.customerName(), request.customerPhone(),
                request.priority() != null ? request.priority() : TicketPriority.NORMAL, null);
        auditLogService.record(organizationId, actingUserId, "TICKET_CREATED", "Ticket", ticket.getId(),
                "Création du ticket " + ticket.getTicketNumber());
        return TicketMapper.toResponse(ticket);
    }

    /** Utilisé par le check-in d'un rendez-vous (appointment.service). */
    public Ticket createFromAppointment(UUID organizationId, UUID appointmentId, UUID serviceId, String customerName, String customerPhone) {
        return createTicket(organizationId, serviceId, customerName, customerPhone, TicketPriority.NORMAL, appointmentId);
    }

    private Ticket createTicket(
            UUID organizationId, UUID serviceId, String customerName, String customerPhone,
            TicketPriority priority, UUID appointmentId) {
        ServiceOffering service = getServiceOrThrow(organizationId, serviceId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization", organizationId));
        Queue queue = queueRepository.findByServiceId(service.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Queue for service", service.getId()));

        String ticketNumber = ticketNumberGeneratorService.generateNext(service, organization);

        Ticket ticket = ticketRepository.save(Ticket.builder()
                .ticketNumber(ticketNumber)
                .organizationId(organizationId)
                .serviceId(service.getId())
                .queueId(queue.getId())
                .customerName(customerName)
                .customerPhone(customerPhone)
                .priority(priority)
                .status(TicketStatus.WAITING)
                .appointmentId(appointmentId)
                .build());

        recalculatePositions(queue.getId());
        // recalculatePositions est une requête bulk native : elle ne met pas à jour l'entité
        // JPA déjà chargée dans cette session (identity map). On recalcule donc la position de
        // CE ticket explicitement pour la réponse, plutôt que de re-findById (qui renverrait
        // l'instance en cache, pas la valeur fraîche écrite par le bulk update).
        ticket.setPosition((int) ticketRepository.countByQueueIdAndStatusAndCreatedAtBefore(
                        queue.getId(), TicketStatus.WAITING, ticket.getCreatedAt())
                + 1);
        realtimeEventPublisher.publishTicketEvent("TICKET_CREATED", ticket);
        realtimeEventPublisher.publishQueueUpdated(queue.getId(), organizationId);
        return ticket;
    }

    public TicketResponse callNext(UUID counterId, UUID agentUserId) {
        Counter counter = getCounterOrThrow(counterId);
        ensureAgentOnCounter(counter, agentUserId);

        List<UUID> serviceIds = counterServiceAssignmentRepository.findServiceIdsByCounterId(counterId);
        if (serviceIds.isEmpty()) {
            throw new QueueEmptyException("Aucun service n'est assigné à ce guichet");
        }
        Map<UUID, ServiceOffering> servicesById = serviceOfferingRepository.findAllById(serviceIds).stream()
                .collect(Collectors.toMap(ServiceOffering::getId, Function.identity()));

        Ticket ticket = nextTicketSelectorService.selectNext(serviceIds, servicesById)
                .orElseThrow(() -> new QueueEmptyException("Aucun ticket en attente pour ce guichet"));

        assignCall(ticket, counter, agentUserId);
        auditLogService.record(counter.getOrganizationId(), agentUserId, "TICKET_CALLED", "Ticket", ticket.getId(),
                ticket.getTicketNumber() + " -> guichet " + counter.getName());
        return TicketMapper.toResponse(ticket);
    }

    /** Appel manuel d'un ticket précis, en dérogation au FIFO/priorité (override MANAGER/ADMIN). */
    public TicketResponse callSpecific(UUID ticketId, UUID counterId, UUID agentUserId) {
        Ticket ticket = getEntity(ticketId);
        Counter counter = getCounterOrThrow(counterId);
        ensureAgentOnCounter(counter, agentUserId);
        if (!counterServiceAssignmentRepository.findServiceIdsByCounterId(counterId).contains(ticket.getServiceId())) {
            throw new UnauthorizedActionException("Ce guichet ne traite pas le service de ce ticket");
        }
        if (ticket.getStatus() != TicketStatus.WAITING) {
            throw new TicketAlreadyCalledException("Ce ticket a déjà été appelé ou traité");
        }
        assignCall(ticket, counter, agentUserId);
        auditLogService.record(counter.getOrganizationId(), agentUserId, "TICKET_CALLED", "Ticket", ticket.getId(),
                ticket.getTicketNumber() + " -> guichet " + counter.getName() + " (appel manuel)");
        return TicketMapper.toResponse(ticket);
    }

    private void assignCall(Ticket ticket, Counter counter, UUID agentUserId) {
        TicketStateMachine.ensureTransition(ticket.getStatus(), TicketStatus.CALLED);
        ticket.setStatus(TicketStatus.CALLED);
        ticket.setCounterId(counter.getId());
        ticket.setServedBy(agentUserId);
        ticket.setCalledAt(Instant.now());
        ticketRepository.save(ticket);
        setCounterStatus(counter.getId(), CounterStatus.BUSY);
        recalculatePositions(ticket.getQueueId());
        realtimeEventPublisher.publishTicketEvent("TICKET_CALLED", ticket);
        realtimeEventPublisher.publishQueueUpdated(ticket.getQueueId(), ticket.getOrganizationId());
    }

    public TicketResponse recall(UUID ticketId, UUID agentUserId) {
        Ticket ticket = getEntity(ticketId);
        ensureServedBy(ticket, agentUserId);
        TicketStateMachine.ensureTransition(ticket.getStatus(), TicketStatus.CALLED);
        ticket.setCalledAt(Instant.now());
        ticketRepository.save(ticket);
        auditLogService.record(ticket.getOrganizationId(), agentUserId, "TICKET_RECALLED", "Ticket", ticket.getId(), null);
        realtimeEventPublisher.publishTicketEvent("TICKET_RECALLED", ticket);
        return TicketMapper.toResponse(ticket);
    }

    public TicketResponse start(UUID ticketId, UUID agentUserId) {
        Ticket ticket = getEntity(ticketId);
        ensureServedBy(ticket, agentUserId);
        TicketStateMachine.ensureTransition(ticket.getStatus(), TicketStatus.IN_SERVICE);
        ticket.setStatus(TicketStatus.IN_SERVICE);
        ticket.setStartedAt(Instant.now());
        ticketRepository.save(ticket);
        auditLogService.record(ticket.getOrganizationId(), agentUserId, "TICKET_STARTED", "Ticket", ticket.getId(), null);
        realtimeEventPublisher.publishTicketEvent("TICKET_STARTED", ticket);
        return TicketMapper.toResponse(ticket);
    }

    public TicketResponse complete(UUID ticketId, UUID agentUserId) {
        Ticket ticket = getEntity(ticketId);
        ensureServedBy(ticket, agentUserId);
        TicketStateMachine.ensureTransition(ticket.getStatus(), TicketStatus.COMPLETED);
        ticket.setStatus(TicketStatus.COMPLETED);
        ticket.setCompletedAt(Instant.now());
        ticketRepository.save(ticket);
        setCounterStatus(ticket.getCounterId(), CounterStatus.AVAILABLE);
        auditLogService.record(ticket.getOrganizationId(), agentUserId, "TICKET_COMPLETED", "Ticket", ticket.getId(), null);
        realtimeEventPublisher.publishTicketEvent("TICKET_COMPLETED", ticket);
        return TicketMapper.toResponse(ticket);
    }

    public TicketResponse cancel(UUID ticketId, UUID actingUserId) {
        Ticket ticket = getEntity(ticketId);
        TicketStatus previousStatus = ticket.getStatus();
        UUID previousCounterId = ticket.getCounterId();
        TicketStateMachine.ensureTransition(previousStatus, TicketStatus.CANCELLED);

        ticket.setStatus(TicketStatus.CANCELLED);
        ticket.setCancelledAt(Instant.now());
        ticketRepository.save(ticket);

        if (previousStatus == TicketStatus.CALLED || previousStatus == TicketStatus.IN_SERVICE) {
            setCounterStatus(previousCounterId, CounterStatus.AVAILABLE);
        }
        recalculatePositions(ticket.getQueueId());
        auditLogService.record(ticket.getOrganizationId(), actingUserId, "TICKET_CANCELLED", "Ticket", ticket.getId(), null);
        realtimeEventPublisher.publishTicketEvent("TICKET_CANCELLED", ticket);
        realtimeEventPublisher.publishQueueUpdated(ticket.getQueueId(), ticket.getOrganizationId());
        return TicketMapper.toResponse(ticket);
    }

    public TicketResponse markNoShow(UUID ticketId, UUID agentUserId) {
        Ticket ticket = getEntity(ticketId);
        if (agentUserId != null) {
            ensureServedBy(ticket, agentUserId);
        }
        TicketStateMachine.ensureTransition(ticket.getStatus(), TicketStatus.NO_SHOW);
        UUID counterId = ticket.getCounterId();
        ticket.setStatus(TicketStatus.NO_SHOW);
        ticketRepository.save(ticket);
        setCounterStatus(counterId, CounterStatus.AVAILABLE);
        auditLogService.record(ticket.getOrganizationId(), agentUserId, "TICKET_NO_SHOW", "Ticket", ticket.getId(), null);
        realtimeEventPublisher.publishTicketEvent("TICKET_NO_SHOW", ticket);
        return TicketMapper.toResponse(ticket);
    }

    public TicketResponse transfer(UUID ticketId, UUID actingAgentId, TicketTransferRequest request) {
        Ticket ticket = getEntity(ticketId);
        ServiceOffering targetService = getServiceOrThrow(ticket.getOrganizationId(), request.toServiceId());
        if (targetService.getId().equals(ticket.getServiceId())) {
            throw new com.gestattente.waitingroom.common.exception.InvalidTicketStateException("Le ticket est déjà dans ce service");
        }
        Queue targetQueue = queueRepository.findByServiceId(targetService.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Queue for service", targetService.getId()));

        TicketStatus previousStatus = ticket.getStatus();
        UUID previousQueueId = ticket.getQueueId();
        UUID previousServiceId = ticket.getServiceId();
        UUID previousCounterId = ticket.getCounterId();
        if (previousStatus != TicketStatus.WAITING) {
            TicketStateMachine.ensureTransition(previousStatus, TicketStatus.WAITING);
        }

        ticket.setServiceId(targetService.getId());
        ticket.setQueueId(targetQueue.getId());
        ticket.setCounterId(null);
        ticket.setServedBy(null);
        ticket.setStatus(TicketStatus.WAITING);
        ticketRepository.save(ticket);

        ticketTransferRepository.save(TicketTransfer.builder()
                .ticketId(ticket.getId())
                .fromServiceId(previousServiceId)
                .toServiceId(targetService.getId())
                .fromAgentId(actingAgentId)
                .fromCounterId(previousCounterId)
                .reason(request.reason())
                .build());

        if (previousStatus == TicketStatus.CALLED || previousStatus == TicketStatus.IN_SERVICE) {
            setCounterStatus(previousCounterId, CounterStatus.AVAILABLE);
        }
        recalculatePositions(previousQueueId);
        recalculatePositions(targetQueue.getId());

        auditLogService.record(ticket.getOrganizationId(), actingAgentId, "TICKET_TRANSFERRED", "Ticket", ticket.getId(),
                ticket.getTicketNumber() + " : " + previousServiceId + " -> " + targetService.getId());
        realtimeEventPublisher.publishTicketEvent("TICKET_TRANSFERRED", ticket);
        realtimeEventPublisher.publishQueueUpdated(previousQueueId, ticket.getOrganizationId());
        realtimeEventPublisher.publishQueueUpdated(targetQueue.getId(), ticket.getOrganizationId());
        return TicketMapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public TicketResponse get(UUID id) {
        return TicketMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public TicketStatusResponse getStatus(UUID id) {
        Ticket ticket = getEntity(id);
        int peopleAhead = (int) ticketRepository.countByQueueIdAndStatusAndCreatedAtBefore(
                ticket.getQueueId(), TicketStatus.WAITING, ticket.getCreatedAt());
        ServiceOffering service = serviceOfferingRepository.findById(ticket.getServiceId())
                .orElseThrow(() -> new ResourceNotFoundException("ServiceOffering", ticket.getServiceId()));
        int estimatedWaitMinutes = peopleAhead * service.getEstimatedServiceTime();
        return TicketMapper.toStatusResponse(ticket, peopleAhead, estimatedWaitMinutes);
    }

    @Transactional(readOnly = true)
    public Page<TicketResponse> list(UUID organizationId, UUID serviceId, TicketStatus status, Pageable pageable) {
        Specification<Ticket> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (serviceId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("serviceId"), serviceId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return ticketRepository.findAll(spec, pageable).map(TicketMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<TicketResponse> listByQueue(UUID queueId, TicketStatus status, Pageable pageable) {
        return ticketRepository.findByQueueIdAndStatus(queueId, status, pageable).map(TicketMapper::toResponse);
    }

    private void recalculatePositions(UUID queueId) {
        ticketRepository.recalculatePositionsForQueue(queueId);
    }

    private void setCounterStatus(UUID counterId, CounterStatus status) {
        if (counterId == null) {
            return;
        }
        counterRepository.findById(counterId).ifPresent(counter -> {
            counter.setStatus(status);
            Counter saved = counterRepository.save(counter);
            realtimeEventPublisher.publishCounterStatusChanged(saved);
        });
    }

    private void ensureServedBy(Ticket ticket, UUID agentUserId) {
        if (ticket.getServedBy() == null || !ticket.getServedBy().equals(agentUserId)) {
            throw new UnauthorizedActionException("Ce ticket n'est pas traité par vous");
        }
    }

    private void ensureAgentOnCounter(Counter counter, UUID agentUserId) {
        if (counter.getCurrentAgentId() == null || !counter.getCurrentAgentId().equals(agentUserId)) {
            throw new UnauthorizedActionException("Vous n'êtes pas connecté à ce guichet");
        }
    }

    private Counter getCounterOrThrow(UUID counterId) {
        return counterRepository.findById(counterId).orElseThrow(() -> new ResourceNotFoundException("Counter", counterId));
    }

    private ServiceOffering getServiceOrThrow(UUID organizationId, UUID serviceId) {
        ServiceOffering service = serviceOfferingRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceOffering", serviceId));
        if (!service.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("ServiceOffering", serviceId);
        }
        return service;
    }

    Ticket getEntity(UUID id) {
        return ticketRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ticket", id));
    }
}
