package com.gestattente.waitingroom.audit.service;

import com.gestattente.waitingroom.audit.dto.AuditLogResponse;
import com.gestattente.waitingroom.audit.entity.AuditLog;
import com.gestattente.waitingroom.audit.mapper.AuditLogMapper;
import com.gestattente.waitingroom.audit.repository.AuditLogRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    /**
     * Participe à la transaction appelante (propagation par défaut) : l'entrée d'audit ne doit
     * survivre que si l'action métier qu'elle décrit a réellement été validée. Une propagation
     * REQUIRES_NEW casserait par ailleurs les FK sur des entités créées dans la même transaction
     * (ex. organization_id lors de l'inscription d'un établissement).
     */
    @Transactional
    public void record(UUID organizationId, UUID userId, String action, String entityType, UUID entityId, String description) {
        auditLogRepository.save(AuditLog.builder()
                .organizationId(organizationId)
                .userId(userId)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(description)
                .build());
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> list(
            UUID organizationId, String action, String entityType, Instant from, Instant to, Pageable pageable) {
        Specification<AuditLog> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (action != null && !action.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), action));
        }
        if (entityType != null && !entityType.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), entityType));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }
        return auditLogRepository.findAll(spec, pageable).map(AuditLogMapper::toResponse);
    }
}
