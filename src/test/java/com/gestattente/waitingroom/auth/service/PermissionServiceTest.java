package com.gestattente.waitingroom.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gestattente.waitingroom.auth.entity.Permission;
import com.gestattente.waitingroom.auth.entity.RolePermission;
import com.gestattente.waitingroom.auth.repository.PermissionRepository;
import com.gestattente.waitingroom.auth.repository.RolePermissionRepository;
import com.gestattente.waitingroom.common.enums.UserRole;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @InjectMocks
    private PermissionService permissionService;

    @Test
    void resolvesOrganizationOverrideInsteadOfGlobalDefaults() {
        UUID organizationId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        RolePermission override = RolePermission.builder()
                .role(UserRole.AGENT).permissionId(permissionId).organizationId(organizationId).build();
        when(rolePermissionRepository.findByRoleAndOrganizationId(UserRole.AGENT, organizationId))
                .thenReturn(List.of(override));

        Permission permission = Permission.builder().code("TICKET_CALL").build();
        ReflectionTestUtils.setField(permission, "id", permissionId);
        when(permissionRepository.findAllById(List.of(permissionId))).thenReturn(List.of(permission));

        Set<String> codes = permissionService.getEffectivePermissionCodes(UserRole.AGENT, organizationId);

        assertThat(codes).containsExactly("TICKET_CALL");
        verify(rolePermissionRepository, never()).findByRoleAndOrganizationIdIsNull(any());
    }

    @Test
    void fallsBackToGlobalDefaultsWhenNoOrganizationOverrideExists() {
        UUID organizationId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        when(rolePermissionRepository.findByRoleAndOrganizationId(UserRole.AGENT, organizationId)).thenReturn(List.of());
        RolePermission globalDefault = RolePermission.builder().role(UserRole.AGENT).permissionId(permissionId).build();
        when(rolePermissionRepository.findByRoleAndOrganizationIdIsNull(UserRole.AGENT)).thenReturn(List.of(globalDefault));

        Permission permission = Permission.builder().code("TICKET_VIEW").build();
        ReflectionTestUtils.setField(permission, "id", permissionId);
        when(permissionRepository.findAllById(List.of(permissionId))).thenReturn(List.of(permission));

        Set<String> codes = permissionService.getEffectivePermissionCodes(UserRole.AGENT, organizationId);

        assertThat(codes).containsExactly("TICKET_VIEW");
    }

    @Test
    void hasPermissionReflectsResolvedCodeSet() {
        UUID organizationId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        when(rolePermissionRepository.findByRoleAndOrganizationId(UserRole.RECEPTIONIST, organizationId)).thenReturn(List.of());
        RolePermission globalDefault =
                RolePermission.builder().role(UserRole.RECEPTIONIST).permissionId(permissionId).build();
        when(rolePermissionRepository.findByRoleAndOrganizationIdIsNull(UserRole.RECEPTIONIST)).thenReturn(List.of(globalDefault));

        Permission permission = Permission.builder().code("TICKET_CREATE").build();
        ReflectionTestUtils.setField(permission, "id", permissionId);
        when(permissionRepository.findAllById(List.of(permissionId))).thenReturn(List.of(permission));

        assertThat(permissionService.hasPermission(UserRole.RECEPTIONIST, organizationId, "TICKET_CREATE")).isTrue();
        assertThat(permissionService.hasPermission(UserRole.RECEPTIONIST, organizationId, "SERVICE_MANAGE")).isFalse();
    }

    @Test
    void updateForOrganizationReplacesExistingOverrides() {
        UUID organizationId = UUID.randomUUID();
        Permission permission = Permission.builder().code("TICKET_CALL").build();
        ReflectionTestUtils.setField(permission, "id", UUID.randomUUID());
        when(permissionRepository.findByCode("TICKET_CALL")).thenReturn(java.util.Optional.of(permission));
        when(rolePermissionRepository.findByRoleAndOrganizationId(eq(UserRole.AGENT), eq(organizationId)))
                .thenReturn(List.of());

        permissionService.updateForOrganization(organizationId, UserRole.AGENT, List.of("TICKET_CALL"));

        verify(rolePermissionRepository).deleteByRoleAndOrganizationId(UserRole.AGENT, organizationId);
        verify(rolePermissionRepository)
                .save(org.mockito.ArgumentMatchers.argThat(rp -> rp.getRole() == UserRole.AGENT
                        && organizationId.equals(rp.getOrganizationId())));
    }
}
