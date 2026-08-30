package com.gestattente.waitingroom.user.service;

import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.enums.UserStatus;
import com.gestattente.waitingroom.common.exception.ConflictException;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.user.dto.UserCreateRequest;
import com.gestattente.waitingroom.user.dto.UserResponse;
import com.gestattente.waitingroom.user.dto.UserUpdateRequest;
import com.gestattente.waitingroom.user.entity.User;
import com.gestattente.waitingroom.user.mapper.UserMapper;
import com.gestattente.waitingroom.user.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public UserResponse create(UUID organizationId, UUID actingUserId, UserCreateRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("EMAIL_TAKEN", "Cette adresse e-mail est déjà utilisée");
        }
        User entity = UserMapper.toEntity(request, organizationId, passwordEncoder.encode(request.password()));
        entity = userRepository.save(entity);
        auditLogService.record(organizationId, actingUserId, "USER_CREATED", "User", entity.getId(),
                "Création de l'utilisateur " + entity.getEmail());
        return UserMapper.toResponse(entity);
    }

    public UserResponse update(UUID id, UUID actingUserId, UserUpdateRequest request) {
        User entity = getEntity(id);
        UserMapper.updateEntity(entity, request);
        User saved = userRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "USER_UPDATED", "User", id,
                "Modification de l'utilisateur " + saved.getEmail());
        return UserMapper.toResponse(saved);
    }

    public UserResponse updateStatus(UUID id, UUID actingUserId, UserStatus status) {
        User entity = getEntity(id);
        entity.setStatus(status);
        User saved = userRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "USER_STATUS_CHANGED", "User", id,
                "Statut de " + saved.getEmail() + " changé en " + status);
        return UserMapper.toResponse(saved);
    }

    public UserResponse updateRole(UUID id, UUID actingUserId, UserRole role) {
        User entity = getEntity(id);
        entity.setRole(role);
        User saved = userRepository.save(entity);
        auditLogService.record(saved.getOrganizationId(), actingUserId, "USER_ROLE_CHANGED", "User", id,
                "Rôle de " + saved.getEmail() + " changé en " + role);
        return UserMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return UserMapper.toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(UUID organizationId, UserRole role, UserStatus status, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> cb.equal(root.get("organizationId"), organizationId);
        if (role != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return userRepository.findAll(spec, pageable).map(UserMapper::toResponse);
    }

    User getEntity(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
