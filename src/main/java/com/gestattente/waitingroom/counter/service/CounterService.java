package com.gestattente.waitingroom.counter.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.CounterStatus;
import com.gestattente.waitingroom.common.event.RealtimeEventPublisher;
import com.gestattente.waitingroom.common.exception.ConflictException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.common.exception.UnauthorizedActionException;
import com.gestattente.waitingroom.counter.dto.AssignServicesRequest;
import com.gestattente.waitingroom.counter.dto.CounterCreateRequest;
import com.gestattente.waitingroom.counter.dto.CounterResponse;
import com.gestattente.waitingroom.counter.dto.CounterUpdateRequest;
import com.gestattente.waitingroom.counter.entity.Counter;
import com.gestattente.waitingroom.counter.entity.CounterServiceAssignment;
import com.gestattente.waitingroom.counter.entity.CounterServiceAssignmentId;
import com.gestattente.waitingroom.counter.mapper.CounterMapper;
import com.gestattente.waitingroom.counter.repository.CounterRepository;
import com.gestattente.waitingroom.counter.repository.CounterServiceAssignmentRepository;
import java.util.List;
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
public class CounterService {

    private final CounterRepository counterRepository;
    private final CounterServiceAssignmentRepository assignmentRepository;
    private final AuditLogService auditLogService;
    private final RealtimeEventPublisher realtimeEventPublisher;

    public CounterResponse create(UUID organizationId, UUID actingUserId, CounterCreateRequest request) {
        Counter saved = counterRepository.save(CounterMapper.toEntity(request, organizationId));
        replaceAssignments(saved.getId(), request.serviceIds());

        auditLogService.record(organizationId, actingUserId, "COUNTER_CREATED", "Counter", saved.getId(),
                "Création du guichet " + saved.getName());

        return CounterMapper.toResponse(saved, request.serviceIds());
    }

    public CounterResponse update(UUID id, UUID actingUserId, CounterUpdateRequest request) {
        Counter entity = getEntity(id);
        CounterMapper.updateEntity(entity, request);
        Counter saved = counterRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "COUNTER_UPDATED", "Counter", id,
                "Modification du guichet " + saved.getName());
        return CounterMapper.toResponse(saved, assignmentRepository.findServiceIdsByCounterId(id));
    }

    public CounterResponse updateStatus(UUID id, UUID actingUserId, CounterStatus status) {
        Counter entity = getEntity(id);
        entity.setStatus(status);
        Counter saved = counterRepository.save(entity);
        realtimeEventPublisher.publishCounterStatusChanged(saved);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "COUNTER_STATUS_CHANGED", "Counter", id,
                "Statut de " + saved.getName() + " changé en " + status);
        return CounterMapper.toResponse(saved, assignmentRepository.findServiceIdsByCounterId(id));
    }

    public CounterResponse assignServices(UUID id, UUID actingUserId, AssignServicesRequest request) {
        Counter entity = getEntity(id);
        replaceAssignments(id, request.serviceIds());
        auditLogService.record(entity.getOrganizationId(), actingUserId, "COUNTER_SERVICES_REASSIGNED", "Counter", id,
                "Réassignation des services du guichet " + entity.getName());
        return CounterMapper.toResponse(entity, request.serviceIds());
    }

    public void delete(UUID id, UUID actingUserId) {
        Counter entity = getEntity(id);
        counterRepository.delete(entity);
        auditLogService.record(entity.getOrganizationId(), actingUserId, "COUNTER_DELETED", "Counter", id,
                "Suppression du guichet " + entity.getName());
    }

    @Transactional(readOnly = true)
    public CounterResponse get(UUID id) {
        Counter entity = getEntity(id);
        return CounterMapper.toResponse(entity, assignmentRepository.findServiceIdsByCounterId(id));
    }

    @Transactional(readOnly = true)
    public Page<CounterResponse> list(UUID organizationId, CounterStatus status, Pageable pageable) {
        Specification<Counter> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return counterRepository.findAll(spec, pageable)
                .map(counter -> CounterMapper.toResponse(counter, assignmentRepository.findServiceIdsByCounterId(counter.getId())));
    }

    public CounterResponse loginAgent(UUID counterId, UUID agentUserId) {
        if (counterRepository.existsByCurrentAgentId(agentUserId)) {
            throw new ConflictException("AGENT_ALREADY_ON_COUNTER", "Cet agent est déjà connecté à un autre guichet");
        }
        Counter entity = getEntity(counterId);
        entity.setCurrentAgentId(agentUserId);
        entity.setStatus(CounterStatus.AVAILABLE);
        Counter saved = counterRepository.save(entity);
        realtimeEventPublisher.publishCounterStatusChanged(saved);
        auditLogService.record(saved.getOrganizationId(), agentUserId, "COUNTER_AGENT_LOGIN", "Counter", counterId,
                "Connexion au guichet " + saved.getName());
        return CounterMapper.toResponse(saved, assignmentRepository.findServiceIdsByCounterId(counterId));
    }

    public CounterResponse logoutAgent(UUID counterId, UUID agentUserId) {
        Counter entity = getEntity(counterId);
        if (entity.getCurrentAgentId() == null || !entity.getCurrentAgentId().equals(agentUserId)) {
            throw new UnauthorizedActionException("Cet agent n'est pas connecté à ce guichet");
        }
        entity.setCurrentAgentId(null);
        entity.setStatus(CounterStatus.OFFLINE);
        Counter saved = counterRepository.save(entity);
        realtimeEventPublisher.publishCounterStatusChanged(saved);
        auditLogService.record(saved.getOrganizationId(), agentUserId, "COUNTER_AGENT_LOGOUT", "Counter", counterId,
                "Déconnexion du guichet " + saved.getName());
        return CounterMapper.toResponse(saved, assignmentRepository.findServiceIdsByCounterId(counterId));
    }

    private void replaceAssignments(UUID counterId, List<UUID> serviceIds) {
        assignmentRepository.deleteByIdCounterId(counterId);
        for (UUID serviceId : serviceIds) {
            assignmentRepository.save(new CounterServiceAssignment(new CounterServiceAssignmentId(counterId, serviceId)));
        }
    }

    Counter getEntity(UUID id) {
        return counterRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Counter", id));
    }
}
