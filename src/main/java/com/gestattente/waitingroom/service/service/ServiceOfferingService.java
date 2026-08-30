package com.gestattente.waitingroom.service.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.QueueStatus;
import com.gestattente.waitingroom.common.enums.ServiceStatus;
import com.gestattente.waitingroom.common.exception.ConflictException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.queue.entity.Queue;
import com.gestattente.waitingroom.queue.repository.QueueRepository;
import com.gestattente.waitingroom.service.dto.ServiceCreateRequest;
import com.gestattente.waitingroom.service.dto.ServiceResponse;
import com.gestattente.waitingroom.service.dto.ServiceUpdateRequest;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.service.mapper.ServiceMapper;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ServiceOfferingService {

    private final ServiceOfferingRepository serviceOfferingRepository;
    private final QueueRepository queueRepository;
    private final AuditLogService auditLogService;

    public ServiceResponse create(UUID organizationId, UUID actingUserId, ServiceCreateRequest request) {
        if (serviceOfferingRepository.existsByOrganizationIdAndCode(organizationId, request.code())) {
            throw new ConflictException("SERVICE_CODE_TAKEN", "Ce code de service est déjà utilisé");
        }
        if (serviceOfferingRepository.existsByOrganizationIdAndPrefix(organizationId, request.prefix())) {
            throw new ConflictException("SERVICE_PREFIX_TAKEN", "Ce préfixe de ticket est déjà utilisé");
        }
        ServiceOffering saved = serviceOfferingRepository.save(ServiceMapper.toEntity(request, organizationId));

        queueRepository.save(Queue.builder()
                .organizationId(organizationId)
                .serviceId(saved.getId())
                .status(QueueStatus.ACTIVE)
                .build());

        auditLogService.record(organizationId, actingUserId, "SERVICE_CREATED", "ServiceOffering", saved.getId(),
                "Création du service " + saved.getName());

        return ServiceMapper.toResponse(saved);
    }

    public ServiceResponse update(UUID id, UUID actingUserId, ServiceUpdateRequest request) {
        ServiceOffering entity = getEntity(id);
        ServiceMapper.updateEntity(entity, request);
        ServiceOffering saved = serviceOfferingRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "SERVICE_UPDATED", "ServiceOffering", id,
                "Modification du service " + saved.getName());
        return ServiceMapper.toResponse(saved);
    }

    public ServiceResponse updateStatus(UUID id, UUID actingUserId, ServiceStatus status) {
        ServiceOffering entity = getEntity(id);
        entity.setStatus(status);
        ServiceOffering saved = serviceOfferingRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "SERVICE_STATUS_CHANGED", "ServiceOffering", id,
                "Statut de " + saved.getName() + " changé en " + status);
        return ServiceMapper.toResponse(saved);
    }

    public void delete(UUID id, UUID actingUserId) {
        ServiceOffering entity = getEntity(id);
        try {
            serviceOfferingRepository.delete(entity);
            auditLogService.record(entity.getOrganizationId(), actingUserId, "SERVICE_DELETED", "ServiceOffering", id,
                    "Suppression du service " + entity.getName());
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("SERVICE_IN_USE", "Ce service ne peut pas être supprimé : des tickets y font référence");
        }
    }

    @Transactional(readOnly = true)
    public ServiceResponse get(UUID id) {
        return ServiceMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public Page<ServiceResponse> list(UUID organizationId, ServiceStatus status, Pageable pageable) {
        Specification<ServiceOffering> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return serviceOfferingRepository.findAll(spec, pageable).map(ServiceMapper::toResponse);
    }

    ServiceOffering getEntity(UUID id) {
        return serviceOfferingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("ServiceOffering", id));
    }
}
