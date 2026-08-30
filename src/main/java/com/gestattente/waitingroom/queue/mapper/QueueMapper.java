package com.gestattente.waitingroom.queue.mapper;

import com.gestattente.waitingroom.queue.dto.QueueResponse;
import com.gestattente.waitingroom.queue.entity.Queue;

public final class QueueMapper {

    private QueueMapper() {
    }

    public static QueueResponse toResponse(Queue entity) {
        return new QueueResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getServiceId(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
