package com.gestattente.waitingroom.organization.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.OrganizationStatus;
import com.gestattente.waitingroom.common.exception.ConflictException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.organization.dto.OrganizationCreateRequest;
import com.gestattente.waitingroom.organization.dto.OrganizationResponse;
import com.gestattente.waitingroom.organization.dto.OrganizationUpdateRequest;
import com.gestattente.waitingroom.organization.entity.Organization;
import com.gestattente.waitingroom.organization.mapper.OrganizationMapper;
import com.gestattente.waitingroom.organization.repository.OrganizationRepository;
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
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public OrganizationResponse create(UUID actingUserId, OrganizationCreateRequest request) {
        if (organizationRepository.existsByCode(request.code())) {
            throw new ConflictException("ORGANIZATION_CODE_TAKEN", "Ce code d'établissement est déjà utilisé");
        }
        Organization saved = organizationRepository.save(OrganizationMapper.toEntity(request));
        auditLogService.record(saved.getId(), actingUserId, "ORGANIZATION_CREATED", "Organization", saved.getId(),
                "Création de l'établissement " + saved.getName());
        return OrganizationMapper.toResponse(saved);
    }

    public OrganizationResponse update(UUID id, UUID actingUserId, OrganizationUpdateRequest request) {
        Organization entity = getEntity(id);
        OrganizationMapper.updateEntity(entity, request);
        Organization saved = organizationRepository.save(entity);
        auditLogService.record(id, actingUserId, "ORGANIZATION_UPDATED", "Organization", id,
                "Modification de l'établissement " + saved.getName());
        return OrganizationMapper.toResponse(saved);
    }

    public OrganizationResponse updateStatus(UUID id, UUID actingUserId, OrganizationStatus status) {
        Organization entity = getEntity(id);
        entity.setStatus(status);
        Organization saved = organizationRepository.save(entity);
        auditLogService.record(id, actingUserId, "ORGANIZATION_STATUS_CHANGED", "Organization", id,
                "Statut changé en " + status);
        return OrganizationMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse get(UUID id) {
        return OrganizationMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public Page<OrganizationResponse> list(String search, OrganizationStatus status, Pageable pageable) {
        Specification<Organization> spec = Specification.where(null);
        if (search != null && !search.isBlank()) {
            String pattern = "%" + search.toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("code")), pattern)));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return organizationRepository.findAll(spec, pageable).map(OrganizationMapper::toResponse);
    }

    private Organization getEntity(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization", id));
    }
}
