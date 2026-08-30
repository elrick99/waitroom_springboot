package com.gestattente.waitingroom.auth.repository;

import com.gestattente.waitingroom.auth.entity.RolePermission;
import com.gestattente.waitingroom.common.enums.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {

    List<RolePermission> findByRoleAndOrganizationIdIsNull(UserRole role);

    List<RolePermission> findByRoleAndOrganizationId(UserRole role, UUID organizationId);

    void deleteByRoleAndOrganizationId(UserRole role, UUID organizationId);

    /**
     * Défauts globaux + éventuelles surcharges de l'organisation pour un rôle donné.
     * La résolution (surcharge prioritaire sur défaut) se fait côté service.
     */
    @Query("""
        SELECT rp FROM RolePermission rp
        WHERE rp.role = :role AND (rp.organizationId IS NULL OR rp.organizationId = :organizationId)
        """)
    List<RolePermission> findEffectiveByRoleAndOrganization(
            @Param("role") UserRole role, @Param("organizationId") UUID organizationId);
}
