package com.gestattente.waitingroom.display.controller;

import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.display.dto.DisplayCreateRequest;
import com.gestattente.waitingroom.display.dto.DisplayCreateResponse;
import com.gestattente.waitingroom.display.dto.DisplayMessageRequest;
import com.gestattente.waitingroom.display.dto.DisplayResponse;
import com.gestattente.waitingroom.display.dto.DisplayStateResponse;
import com.gestattente.waitingroom.display.dto.DisplayUpdateRequest;
import com.gestattente.waitingroom.display.service.DisplayService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Displays", description = "Écrans d'affichage de salle d'attente")
@RestController
@RequestMapping("/api/v1/displays")
@RequiredArgsConstructor
public class DisplayController {

    private final DisplayService displayService;

    @Operation(summary = "Lister les écrans de l'organisation")
    @RequiresPermission("DISPLAY_MANAGE")
    @GetMapping
    public ResponseEntity<PageResponse<DisplayResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(displayService.list(scopedOrganizationId, pageable)));
    }

    @Operation(summary = "Créer un écran", description = "Le token d'appareil (accessToken) n'est renvoyé qu'une seule fois, à la création — seul son hash est conservé en base.")
    @RequiresPermission("DISPLAY_MANAGE")
    @PostMapping
    public ResponseEntity<ApiResponse<DisplayCreateResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody DisplayCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        DisplayCreateResponse created = displayService.create(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of("Écran créé — conservez le token, il ne sera plus jamais affiché", created));
    }

    @Operation(
            summary = "État courant d'un écran",
            description = "Ticket(s) en cours d'appel, historique récent, files en attente. Consommé par l'écran "
                    + "lui-même (en-tête X-Display-Token) ou par un admin (JWT).")
    @SecurityRequirement(name = "bearerAuth")
    @SecurityRequirement(name = "displayToken")
    @RequiresPermission("DISPLAY_VIEW")
    @GetMapping("/{id}/state")
    public ResponseEntity<ApiResponse<DisplayStateResponse>> state(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, displayService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(displayService.getState(id)));
    }

    @Operation(summary = "Modifier un écran")
    @RequiresPermission("DISPLAY_MANAGE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DisplayResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody DisplayUpdateRequest request) {
        OrganizationScope.verify(currentUser, displayService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(displayService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Supprimer un écran")
    @RequiresPermission("DISPLAY_MANAGE")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, displayService.get(id).organizationId());
        displayService.delete(id, currentUser.userId());
        return ResponseEntity.ok(ApiResponse.of("Écran supprimé", null));
    }

    @Operation(summary = "Envoyer un message d'information à un écran", description = "Diffuse un événement DISPLAY_MESSAGE sur le topic WebSocket d'affichage de l'organisation.")
    @RequiresPermission("DISPLAY_MANAGE")
    @PostMapping("/{id}/message")
    public ResponseEntity<ApiResponse<Void>> sendMessage(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody DisplayMessageRequest request) {
        DisplayResponse display = displayService.get(id);
        OrganizationScope.verify(currentUser, display.organizationId());
        displayService.sendMessage(display.organizationId(), currentUser.userId(), request.message());
        return ResponseEntity.ok(ApiResponse.of("Message envoyé", null));
    }
}
