package com.gestattente.waitingroom.display.repository;

import com.gestattente.waitingroom.display.entity.Display;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DisplayRepository extends JpaRepository<Display, UUID>, JpaSpecificationExecutor<Display> {

    Optional<Display> findByAccessTokenHash(String accessTokenHash);

    List<Display> findByOrganizationId(UUID organizationId);
}
