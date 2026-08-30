package com.gestattente.waitingroom.queue.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.QueueStatus;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.queue.dto.QueueResponse;
import com.gestattente.waitingroom.queue.entity.Queue;
import com.gestattente.waitingroom.queue.mapper.QueueMapper;
import com.gestattente.waitingroom.queue.repository.QueueRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class QueueService {

    private final QueueRepository queueRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public QueueResponse get(UUID id) {
        return QueueMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public QueueResponse getByService(UUID serviceId) {
        return QueueMapper.toResponse(queueRepository.findByServiceId(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue for service", serviceId)));
    }

    @Transactional(readOnly = true)
    public List<QueueResponse> list(UUID organizationId) {
        return queueRepository.findByOrganizationId(organizationId).stream().map(QueueMapper::toResponse).toList();
    }

    public QueueResponse pause(UUID id, UUID actingUserId) {
        return updateStatus(id, actingUserId, QueueStatus.PAUSED, "QUEUE_PAUSED");
    }

    public QueueResponse resume(UUID id, UUID actingUserId) {
        return updateStatus(id, actingUserId, QueueStatus.ACTIVE, "QUEUE_RESUMED");
    }

    private QueueResponse updateStatus(UUID id, UUID actingUserId, QueueStatus status, String action) {
        Queue entity = getEntity(id);
        entity.setStatus(status);
        Queue saved = queueRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, action, "Queue", id, null);
        return QueueMapper.toResponse(saved);
    }

    Queue getEntity(UUID id) {
        return queueRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Queue", id));
    }
}
