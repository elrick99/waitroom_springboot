package com.gestattente.waitingroom.auth.service;

import com.gestattente.waitingroom.auth.dto.PermissionResponse;
import com.gestattente.waitingroom.auth.dto.RolePermissionsResponse;
import com.gestattente.waitingroom.auth.entity.Permission;
import com.gestattente.waitingroom.auth.entity.RolePermission;
import com.gestattente.waitingroom.auth.mapper.PermissionMapper;
import com.gestattente.waitingroom.auth.repository.PermissionRepository;
import com.gestattente.waitingroom.auth.repository.RolePermissionRepository;
import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RBAC dynamique : chaque rôle a un jeu de permissions par défaut (global), qu'une organisation
 * peut intégralement remplacer par ses propres permissions (surcharge org-scopée).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PermissionService {

    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    @Transactional(readOnly = true)
    public List<PermissionResponse> listAll() {
        return permissionRepository.findAll().stream().map(PermissionMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RolePermissionsResponse getEffective(UserRole role, UUID organizationId) {
        return new RolePermissionsResponse(role, List.copyOf(getEffectivePermissionCodes(role, organizationId)));
    }

    @Transactional(readOnly = true)
    public Set<String> getEffectivePermissionCodes(UserRole role, UUID organizationId) {
        List<RolePermission> orgSpecific = rolePermissionRepository.findByRoleAndOrganizationId(role, organizationId);
        List<RolePermission> source = orgSpecific.isEmpty()
                ? rolePermissionRepository.findByRoleAndOrganizationIdIsNull(role)
                : orgSpecific;
        Map<UUID, String> codesById = permissionRepository.findAllById(source.stream().map(RolePermission::getPermissionId).toList())
                .stream()
                .collect(Collectors.toMap(Permission::getId, Permission::getCode));
        return source.stream()
                .map(rp -> codesById.get(rp.getPermissionId()))
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(UserRole role, UUID organizationId, String permissionCode) {
        return getEffectivePermissionCodes(role, organizationId).contains(permissionCode);
    }

    public RolePermissionsResponse updateForOrganization(UUID organizationId, UserRole role, List<String> permissionCodes) {
        rolePermissionRepository.deleteByRoleAndOrganizationId(role, organizationId);
        for (String code : permissionCodes) {
            Permission permission = permissionRepository.findByCode(code)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission", code));
            rolePermissionRepository.save(RolePermission.builder()
                    .role(role)
                    .permissionId(permission.getId())
                    .organizationId(organizationId)
                    .build());
        }
        return getEffective(role, organizationId);
    }
}
