package com.gestattente.waitingroom.common.event;

import java.time.Instant;
import java.util.UUID;

public record QueueUpdatedEvent(String type, UUID queueId, UUID organizationId, long waitingCount, Instant timestamp) {

    public QueueUpdatedEvent(UUID queueId, UUID organizationId, long waitingCount, Instant timestamp) {
        this("QUEUE_UPDATED", queueId, organizationId, waitingCount, timestamp);
    }
}
