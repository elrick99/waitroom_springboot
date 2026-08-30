package com.gestattente.waitingroom.service.repository;

import com.gestattente.waitingroom.service.entity.ServiceOffering;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ServiceOfferingRepository
        extends JpaRepository<ServiceOffering, UUID>, JpaSpecificationExecutor<ServiceOffering> {

    Optional<ServiceOffering> findByOrganizationIdAndCode(UUID organizationId, String code);

    List<ServiceOffering> findByOrganizationId(UUID organizationId);

    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);

    boolean existsByOrganizationIdAndPrefix(UUID organizationId, String prefix);

    List<ServiceOffering> findByNoShowTimeoutSecondsIsNotNull();
}
