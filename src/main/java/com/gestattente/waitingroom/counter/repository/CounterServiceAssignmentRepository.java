package com.gestattente.waitingroom.counter.repository;

import com.gestattente.waitingroom.counter.entity.CounterServiceAssignment;
import com.gestattente.waitingroom.counter.entity.CounterServiceAssignmentId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CounterServiceAssignmentRepository
        extends JpaRepository<CounterServiceAssignment, CounterServiceAssignmentId> {

    List<CounterServiceAssignment> findByIdCounterId(UUID counterId);

    void deleteByIdCounterId(UUID counterId);

    @Query("SELECT a.id.serviceId FROM CounterServiceAssignment a WHERE a.id.counterId = :counterId")
    List<UUID> findServiceIdsByCounterId(@Param("counterId") UUID counterId);
}
