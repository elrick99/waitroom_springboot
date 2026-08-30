package com.gestattente.waitingroom.counter.repository;

import com.gestattente.waitingroom.counter.entity.Counter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CounterRepository extends JpaRepository<Counter, UUID>, JpaSpecificationExecutor<Counter> {

    Optional<Counter> findByOrganizationIdAndCode(UUID organizationId, String code);

    List<Counter> findByOrganizationId(UUID organizationId);

    Optional<Counter> findByCurrentAgentId(UUID currentAgentId);

    boolean existsByCurrentAgentId(UUID currentAgentId);
}
