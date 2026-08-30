package com.gestattente.waitingroom.service.controller;

import com.gestattente.waitingroom.common.enums.ServiceStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import com.gestattente.waitingroom.service.dto.ServiceCreateRequest;
import com.gestattente.waitingroom.service.dto.ServiceResponse;
import com.gestattente.waitingroom.service.dto.ServiceStatusUpdateRequest;
import com.gestattente.waitingroom.service.dto.ServiceUpdateRequest;
import com.gestattente.waitingroom.service.service.ServiceOfferingService;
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

@Tag(name = "Services", description = "Services métier d'un établissement (Accueil, Caisse, Crédit...) — chacun possède sa propre file")
@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
public class ServiceController {

    private final ServiceOfferingService serviceOfferingService;

    @Operation(summary = "Lister les services de l'organisation")
    @RequiresPermission("SERVICE_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<ServiceResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) ServiceStatus status,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(serviceOfferingService.list(scopedOrganizationId, status, pageable)));
    }

    @Operation(summary = "Consulter un service")
    @RequiresPermission("SERVICE_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        ServiceResponse response = serviceOfferingService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Créer un service", description = "Crée automatiquement la file d'attente associée (relation 1:1). Le code et le préfixe de ticket doivent être uniques dans l'organisation.")
    @RequiresPermission("SERVICE_MANAGE")
    @PostMapping
    public ResponseEntity<ApiResponse<ServiceResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody ServiceCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        ServiceResponse created = serviceOfferingService.create(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of("Service créé avec succès", created));
    }

    @Operation(summary = "Modifier un service", description = "Le code et le préfixe (utilisés dans la numérotation des tickets) sont immuables et ne font pas partie du corps de la requête.")
    @RequiresPermission("SERVICE_MANAGE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody ServiceUpdateRequest request) {
        OrganizationScope.verify(currentUser, serviceOfferingService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(serviceOfferingService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Activer/désactiver un service")
    @RequiresPermission("SERVICE_MANAGE")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<ServiceResponse>> updateStatus(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody ServiceStatusUpdateRequest request) {
        OrganizationScope.verify(currentUser, serviceOfferingService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(serviceOfferingService.updateStatus(id, currentUser.userId(), request.status())));
    }

    @Operation(summary = "Supprimer un service", description = "Refusé (409) si des tickets référencent encore ce service.")
    @RequiresPermission("SERVICE_MANAGE")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, serviceOfferingService.get(id).organizationId());
        serviceOfferingService.delete(id, currentUser.userId());
        return ResponseEntity.ok(ApiResponse.of("Service supprimé", null));
    }
}
