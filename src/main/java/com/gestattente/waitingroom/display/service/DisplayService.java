package com.gestattente.waitingroom.display.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.event.RealtimeEventPublisher;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.common.exception.UnauthorizedActionException;
import com.gestattente.waitingroom.counter.entity.Counter;
import com.gestattente.waitingroom.counter.repository.CounterRepository;
import com.gestattente.waitingroom.display.dto.DisplayCreateRequest;
import com.gestattente.waitingroom.display.dto.DisplayCreateResponse;
import com.gestattente.waitingroom.display.dto.DisplayResponse;
import com.gestattente.waitingroom.display.dto.DisplayStateResponse;
import com.gestattente.waitingroom.display.dto.DisplayStateResponse.CalledTicketView;
import com.gestattente.waitingroom.display.dto.DisplayStateResponse.WaitingQueueSummary;
import com.gestattente.waitingroom.display.dto.DisplayUpdateRequest;
import com.gestattente.waitingroom.display.entity.Display;
import com.gestattente.waitingroom.display.entity.DisplayServiceAssignment;
import com.gestattente.waitingroom.display.entity.DisplayServiceAssignmentId;
import com.gestattente.waitingroom.display.mapper.DisplayMapper;
import com.gestattente.waitingroom.display.repository.DisplayRepository;
import com.gestattente.waitingroom.display.repository.DisplayServiceAssignmentRepository;
import com.gestattente.waitingroom.security.SecureTokenGenerator;
import com.gestattente.waitingroom.security.TokenHasher;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class DisplayService {

    private final DisplayRepository displayRepository;
    private final DisplayServiceAssignmentRepository displayServiceAssignmentRepository;
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final CounterRepository counterRepository;
    private final TicketRepository ticketRepository;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final AuditLogService auditLogService;

    public void sendMessage(UUID organizationId, UUID actingUserId, String message) {
        realtimeEventPublisher.publishDisplayMessage(organizationId, message);
        auditLogService.record(organizationId, actingUserId, "DISPLAY_MESSAGE_SENT", "Display", null, message);
    }

    public DisplayCreateResponse create(UUID organizationId, UUID actingUserId, DisplayCreateRequest request) {
        String rawToken = SecureTokenGenerator.generate();
        Display saved = displayRepository.save(DisplayMapper.toEntity(request, organizationId, TokenHasher.sha256(rawToken)));
        replaceAssignments(saved.getId(), request.serviceIds());
        auditLogService.record(organizationId, actingUserId, "DISPLAY_CREATED", "Display", saved.getId(),
                "Création de l'écran " + saved.getName());
        return DisplayMapper.toCreateResponse(saved, request.serviceIds(), rawToken);
    }

    public DisplayResponse update(UUID id, UUID actingUserId, DisplayUpdateRequest request) {
        Display entity = getEntity(id);
        DisplayMapper.updateEntity(entity, request);
        entity = displayRepository.save(entity);
        replaceAssignments(id, request.serviceIds());
        auditLogService.record(entity.getOrganizationId(), actingUserId, "DISPLAY_UPDATED", "Display", id,
                "Modification de l'écran " + entity.getName());
        return DisplayMapper.toResponse(entity, request.serviceIds());
    }

    public void delete(UUID id, UUID actingUserId) {
        Display entity = getEntity(id);
        displayRepository.delete(entity);
        auditLogService.record(entity.getOrganizationId(), actingUserId, "DISPLAY_DELETED", "Display", id,
                "Suppression de l'écran " + entity.getName());
    }

    @Transactional(readOnly = true)
    public DisplayResponse get(UUID id) {
        Display entity = getEntity(id);
        return DisplayMapper.toResponse(entity, displayServiceAssignmentRepository.findServiceIdsByDisplayId(id));
    }

    @Transactional(readOnly = true)
    public Page<DisplayResponse> list(UUID organizationId, Pageable pageable) {
        Specification<Display> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        return displayRepository.findAll(spec, pageable)
                .map(d -> DisplayMapper.toResponse(d, displayServiceAssignmentRepository.findServiceIdsByDisplayId(d.getId())));
    }

    @Transactional(readOnly = true)
    public Display authenticateByToken(String rawToken) {
        return displayRepository.findByAccessTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new UnauthorizedActionException("Token d'écran invalide"));
    }

    /** Heartbeat appelé à chaque requête authentifiée d'un écran. */
    public void recordPing(UUID id) {
        displayRepository.findById(id).ifPresent(display -> {
            display.setLastPingAt(Instant.now());
            display.setStatus(com.gestattente.waitingroom.common.enums.DisplayStatus.ONLINE);
            displayRepository.save(display);
        });
    }

    @Transactional(readOnly = true)
    public DisplayStateResponse getState(UUID displayId) {
        getEntity(displayId);
        List<UUID> serviceIds = displayServiceAssignmentRepository.findServiceIdsByDisplayId(displayId);
        if (serviceIds.isEmpty()) {
            return new DisplayStateResponse(displayId, Instant.now(), List.of(), List.of(), List.of());
        }

        Map<UUID, String> serviceNames = serviceOfferingRepository.findAllById(serviceIds).stream()
                .collect(Collectors.toMap(ServiceOffering::getId, ServiceOffering::getName));

        List<Ticket> currentlyServing = ticketRepository.findByServiceIdInAndStatusIn(
                serviceIds, List.of(TicketStatus.CALLED, TicketStatus.IN_SERVICE));
        List<Ticket> recentlyCalled = ticketRepository.findTop10ByServiceIdInAndCalledAtIsNotNullOrderByCalledAtDesc(serviceIds);

        Set<UUID> counterIds = Stream.concat(currentlyServing.stream(), recentlyCalled.stream())
                .map(Ticket::getCounterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> counterNames = counterRepository.findAllById(counterIds).stream()
                .collect(Collectors.toMap(Counter::getId, Counter::getName));

        List<CalledTicketView> currentViews = currentlyServing.stream().map(t -> toView(t, serviceNames, counterNames)).toList();
        List<CalledTicketView> recentViews = recentlyCalled.stream().map(t -> toView(t, serviceNames, counterNames)).toList();

        List<WaitingQueueSummary> waitingQueues = serviceIds.stream()
                .map(serviceId -> new WaitingQueueSummary(
                        serviceId, serviceNames.get(serviceId), ticketRepository.countByServiceIdAndStatus(serviceId, TicketStatus.WAITING)))
                .toList();

        return new DisplayStateResponse(displayId, Instant.now(), currentViews, recentViews, waitingQueues);
    }

    private CalledTicketView toView(Ticket ticket, Map<UUID, String> serviceNames, Map<UUID, String> counterNames) {
        return new CalledTicketView(
                ticket.getTicketNumber(),
                ticket.getServiceId(),
                serviceNames.get(ticket.getServiceId()),
                ticket.getCounterId(),
                ticket.getCounterId() != null ? counterNames.get(ticket.getCounterId()) : null,
                ticket.getPriority(),
                ticket.getCalledAt());
    }

    private void replaceAssignments(UUID displayId, List<UUID> serviceIds) {
        displayServiceAssignmentRepository.deleteByIdDisplayId(displayId);
        for (UUID serviceId : serviceIds) {
            displayServiceAssignmentRepository.save(new DisplayServiceAssignment(new DisplayServiceAssignmentId(displayId, serviceId)));
        }
    }

    private Display getEntity(UUID id) {
        return displayRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Display", id));
    }
}
