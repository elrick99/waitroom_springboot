package com.gestattente.waitingroom.user.repository;

import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.user.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByOrganizationIdAndRole(UUID organizationId, UserRole role);
}
