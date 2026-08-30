package com.gestattente.waitingroom.auth.controller;

import com.gestattente.waitingroom.auth.dto.PermissionResponse;
import com.gestattente.waitingroom.auth.dto.RolePermissionsResponse;
import com.gestattente.waitingroom.auth.dto.UpdateRolePermissionsRequest;
import com.gestattente.waitingroom.auth.service.PermissionService;
import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Permissions", description = "Catalogue des permissions et RBAC dynamique par rôle/organisation")
@RestController
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    @Operation(summary = "Lister toutes les permissions", description = "Catalogue complet des codes de permission disponibles, toutes organisations confondues (référentiel statique).")
    @GetMapping("/api/v1/permissions")
    public ResponseEntity<ApiResponse<List<PermissionResponse>>> listAll() {
        return ResponseEntity.ok(ApiResponse.of(permissionService.listAll()));
    }

    @Operation(
            summary = "Permissions effectives d'un rôle",
            description = "Renvoie la surcharge de l'organisation si elle existe, sinon les défauts globaux du rôle. "
                    + "organizationId requis uniquement pour un SUPER_ADMIN (sinon dérivé du token).")
    @RequiresPermission("PERMISSION_MANAGE")
    @GetMapping("/api/v1/roles/{role}/permissions")
    public ResponseEntity<ApiResponse<RolePermissionsResponse>> getRolePermissions(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UserRole role,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(ApiResponse.of(permissionService.getEffective(role, scopedOrganizationId)));
    }

    @Operation(
            summary = "Remplacer les permissions d'un rôle pour l'organisation",
            description = "Remplace intégralement la surcharge de l'organisation pour ce rôle (les codes non listés sont retirés).")
    @RequiresPermission("PERMISSION_MANAGE")
    @PutMapping("/api/v1/roles/{role}/permissions")
    public ResponseEntity<ApiResponse<RolePermissionsResponse>> updateRolePermissions(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UserRole role,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody UpdateRolePermissionsRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(ApiResponse.of(
                permissionService.updateForOrganization(scopedOrganizationId, role, request.permissionCodes())));
    }
}
