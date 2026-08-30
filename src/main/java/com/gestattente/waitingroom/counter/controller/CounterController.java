package com.gestattente.waitingroom.counter.controller;

import com.gestattente.waitingroom.common.enums.CounterStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.counter.dto.AssignServicesRequest;
import com.gestattente.waitingroom.counter.dto.CounterCreateRequest;
import com.gestattente.waitingroom.counter.dto.CounterResponse;
import com.gestattente.waitingroom.counter.dto.CounterStatusUpdateRequest;
import com.gestattente.waitingroom.counter.dto.CounterUpdateRequest;
import com.gestattente.waitingroom.counter.service.CounterService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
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

@Tag(name = "Counters", description = "Guichets d'un établissement, chacun rattaché à un ou plusieurs services")
@RestController
@RequestMapping("/api/v1/counters")
@RequiredArgsConstructor
public class CounterController {

    private final CounterService counterService;

    @Operation(summary = "Lister les guichets de l'organisation")
    @RequiresPermission("COUNTER_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<CounterResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) CounterStatus status,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(counterService.list(scopedOrganizationId, status, pageable)));
    }

    @Operation(summary = "Consulter un guichet")
    @RequiresPermission("COUNTER_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CounterResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        CounterResponse response = counterService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Créer un guichet", description = "Créé hors service (OFFLINE) tant qu'aucun agent ne s'y connecte.")
    @RequiresPermission("COUNTER_MANAGE")
    @PostMapping
    public ResponseEntity<ApiResponse<CounterResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody CounterCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        CounterResponse created = counterService.create(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of("Guichet créé avec succès", created));
    }

    @Operation(summary = "Modifier un guichet", description = "Le code est immuable et ne fait pas partie du corps de la requête.")
    @RequiresPermission("COUNTER_MANAGE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CounterResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody CounterUpdateRequest request) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(counterService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Changer le statut d'un guichet")
    @RequiresPermission("COUNTER_MANAGE")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<CounterResponse>> updateStatus(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody CounterStatusUpdateRequest request) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(counterService.updateStatus(id, currentUser.userId(), request.status())));
    }

    @Operation(summary = "Réassigner les services d'un guichet", description = "Remplace intégralement la liste des services traités par ce guichet.")
    @RequiresPermission("COUNTER_MANAGE")
    @PostMapping("/{id}/assign-services")
    public ResponseEntity<ApiResponse<CounterResponse>> assignServices(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody AssignServicesRequest request) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(counterService.assignServices(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Se connecter à un guichet", description = "Un agent ne peut être connecté qu'à un seul guichet à la fois (409 si déjà connecté ailleurs).")
    @RequiresPermission("COUNTER_LOGIN")
    @PostMapping("/{id}/login-agent")
    public ResponseEntity<ApiResponse<CounterResponse>> loginAgent(
            @PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of("Connecté au guichet", counterService.loginAgent(id, currentUser.userId())));
    }

    @Operation(summary = "Se déconnecter d'un guichet")
    @RequiresPermission("COUNTER_LOGIN")
    @PostMapping("/{id}/logout-agent")
    public ResponseEntity<ApiResponse<CounterResponse>> logoutAgent(
            @PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of("Déconnecté du guichet", counterService.logoutAgent(id, currentUser.userId())));
    }

    @Operation(summary = "Supprimer un guichet")
    @RequiresPermission("COUNTER_MANAGE")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, counterService.get(id).organizationId());
        counterService.delete(id, currentUser.userId());
        return ResponseEntity.ok(ApiResponse.of("Guichet supprimé", null));
    }
}
