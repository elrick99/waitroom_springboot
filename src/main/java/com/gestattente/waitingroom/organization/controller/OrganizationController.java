package com.gestattente.waitingroom.organization.controller;

import com.gestattente.waitingroom.common.enums.OrganizationStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.organization.dto.OrganizationCreateRequest;
import com.gestattente.waitingroom.organization.dto.OrganizationResponse;
import com.gestattente.waitingroom.organization.dto.OrganizationStatusUpdateRequest;
import com.gestattente.waitingroom.organization.dto.OrganizationUpdateRequest;
import com.gestattente.waitingroom.organization.service.OrganizationService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import io.swagger.v3.oas.annotations.Operation;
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

@Tag(name = "Organizations", description = "Établissements (tenants du SaaS)")
@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    @Operation(summary = "Lister les établissements", description = "Réservé SUPER_ADMIN en pratique (un ADMIN ne voit que le sien via le contrôle d'accès applicatif).")
    @RequiresPermission("ORGANIZATION_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<OrganizationResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) OrganizationStatus status,
            Pageable pageable) {
        return ResponseEntity.ok(PageResponse.of(organizationService.list(search, status, pageable)));
    }

    @Operation(summary = "Consulter un établissement")
    @RequiresPermission("ORGANIZATION_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrganizationResponse>> get(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, id);
        return ResponseEntity.ok(ApiResponse.of(organizationService.get(id)));
    }

    @Operation(summary = "Créer un établissement", description = "Création directe par un SUPER_ADMIN, sans compte ADMIN associé (voir POST /auth/register-organization pour le flux d'inscription self-service).")
    @RequiresPermission("ORGANIZATION_MANAGE")
    @PostMapping
    public ResponseEntity<ApiResponse<OrganizationResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser, @Valid @RequestBody OrganizationCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of("Établissement créé avec succès", organizationService.create(currentUser.userId(), request)));
    }

    @Operation(summary = "Modifier un établissement", description = "Le code (identifiant) est immuable et ne fait pas partie du corps de la requête.")
    @RequiresPermission("ORGANIZATION_MANAGE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<OrganizationResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationUpdateRequest request) {
        OrganizationScope.verify(currentUser, id);
        return ResponseEntity.ok(ApiResponse.of(organizationService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Changer le statut d'un établissement")
    @RequiresPermission("ORGANIZATION_MANAGE")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<OrganizationResponse>> updateStatus(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationStatusUpdateRequest request) {
        OrganizationScope.verify(currentUser, id);
        return ResponseEntity.ok(ApiResponse.of(organizationService.updateStatus(id, currentUser.userId(), request.status())));
    }

    @Operation(summary = "Archiver un établissement", description = "Suppression logique : bascule le statut en ARCHIVED, ne supprime aucune donnée.")
    @RequiresPermission("ORGANIZATION_MANAGE")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> archive(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, id);
        organizationService.updateStatus(id, currentUser.userId(), OrganizationStatus.ARCHIVED);
        return ResponseEntity.ok(ApiResponse.of("Établissement archivé", null));
    }
}
