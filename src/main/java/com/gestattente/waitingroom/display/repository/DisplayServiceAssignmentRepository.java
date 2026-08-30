package com.gestattente.waitingroom.display.repository;

import com.gestattente.waitingroom.display.entity.DisplayServiceAssignment;
import com.gestattente.waitingroom.display.entity.DisplayServiceAssignmentId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DisplayServiceAssignmentRepository
        extends JpaRepository<DisplayServiceAssignment, DisplayServiceAssignmentId> {

    List<DisplayServiceAssignment> findByIdDisplayId(UUID displayId);

    void deleteByIdDisplayId(UUID displayId);

    @Query("SELECT a.id.serviceId FROM DisplayServiceAssignment a WHERE a.id.displayId = :displayId")
    List<UUID> findServiceIdsByDisplayId(@Param("displayId") UUID displayId);
}
