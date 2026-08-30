package com.gestattente.waitingroom.user.controller;

import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.enums.UserStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import com.gestattente.waitingroom.user.dto.UserCreateRequest;
import com.gestattente.waitingroom.user.dto.UserResponse;
import com.gestattente.waitingroom.user.dto.UserRoleUpdateRequest;
import com.gestattente.waitingroom.user.dto.UserStatusUpdateRequest;
import com.gestattente.waitingroom.user.dto.UserUpdateRequest;
import com.gestattente.waitingroom.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Users", description = "Utilisateurs d'un établissement (agents, réceptionnistes, managers, admins)")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Lister les utilisateurs de l'organisation", description = "Filtrable par rôle et statut, paginé.")
    @RequiresPermission("USER_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(userService.list(scopedOrganizationId, role, status, pageable)));
    }

    @Operation(summary = "Consulter un utilisateur")
    @RequiresPermission("USER_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        UserResponse response = userService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Créer un utilisateur", description = "Le mot de passe est haché (BCrypt) avant stockage, jamais renvoyé dans la réponse.")
    @RequiresPermission("USER_CREATE")
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody UserCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        UserResponse created = userService.create(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of("Utilisateur créé avec succès", created));
    }

    @Operation(summary = "Modifier un utilisateur", description = "L'e-mail (identifiant de connexion) est immuable et ne fait pas partie du corps de la requête.")
    @RequiresPermission("USER_UPDATE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody UserUpdateRequest request) {
        OrganizationScope.verify(currentUser, userService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(userService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Activer/désactiver un utilisateur")
    @RequiresPermission("USER_MANAGE_STATUS")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<UserResponse>> updateStatus(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody UserStatusUpdateRequest request) {
        OrganizationScope.verify(currentUser, userService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(userService.updateStatus(id, currentUser.userId(), request.status())));
    }

    @Operation(summary = "Changer le rôle d'un utilisateur")
    @RequiresPermission("USER_MANAGE_ROLE")
    @PatchMapping("/{id}/role")
    public ResponseEntity<ApiResponse<UserResponse>> updateRole(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody UserRoleUpdateRequest request) {
        OrganizationScope.verify(currentUser, userService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(userService.updateRole(id, currentUser.userId(), request.role())));
    }

    @Operation(summary = "Désactiver un utilisateur", description = "Suppression logique : bascule le statut en INACTIVE plutôt que de supprimer le compte (préserve l'historique).")
    @RequiresPermission("USER_MANAGE_STATUS")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivate(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, userService.get(id).organizationId());
        userService.updateStatus(id, currentUser.userId(), UserStatus.INACTIVE);
        return ResponseEntity.ok(ApiResponse.of("Utilisateur désactivé", null));
    }
}
