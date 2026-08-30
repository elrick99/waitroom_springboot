package com.gestattente.waitingroom.queue.repository;

import com.gestattente.waitingroom.queue.entity.Queue;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QueueRepository extends JpaRepository<Queue, UUID> {

    Optional<Queue> findByServiceId(UUID serviceId);

    List<Queue> findByOrganizationId(UUID organizationId);
}
