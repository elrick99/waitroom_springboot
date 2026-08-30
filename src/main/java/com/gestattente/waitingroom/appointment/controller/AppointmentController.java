package com.gestattente.waitingroom.appointment.controller;

import com.gestattente.waitingroom.appointment.dto.AppointmentCreateRequest;
import com.gestattente.waitingroom.appointment.dto.AppointmentResponse;
import com.gestattente.waitingroom.appointment.dto.AppointmentUpdateRequest;
import com.gestattente.waitingroom.appointment.service.AppointmentService;
import com.gestattente.waitingroom.common.enums.AppointmentStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Appointments", description = "Rendez-vous et conversion en ticket à l'arrivée du client")
@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @Operation(summary = "Lister les rendez-vous", description = "Filtrable par service et statut, paginé.")
    @RequiresPermission("APPOINTMENT_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<AppointmentResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) AppointmentStatus status,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(appointmentService.list(scopedOrganizationId, serviceId, status, pageable)));
    }

    @Operation(summary = "Consulter un rendez-vous")
    @RequiresPermission("APPOINTMENT_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        AppointmentResponse response = appointmentService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Créer un rendez-vous", description = "La date programmée doit être future.")
    @RequiresPermission("APPOINTMENT_MANAGE")
    @PostMapping
    public ResponseEntity<ApiResponse<AppointmentResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody AppointmentCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        AppointmentResponse created = appointmentService.create(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of("Rendez-vous créé avec succès", created));
    }

    @Operation(summary = "Modifier un rendez-vous")
    @RequiresPermission("APPOINTMENT_MANAGE")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> update(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody AppointmentUpdateRequest request) {
        OrganizationScope.verify(currentUser, appointmentService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(appointmentService.update(id, currentUser.userId(), request)));
    }

    @Operation(summary = "Confirmer un rendez-vous", description = "SCHEDULED -> CONFIRMED.")
    @RequiresPermission("APPOINTMENT_MANAGE")
    @PatchMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<AppointmentResponse>> confirm(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, appointmentService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(appointmentService.confirm(id, currentUser.userId())));
    }

    @Operation(summary = "Enregistrer l'arrivée du client", description = "Génère un ticket dans la file du service et lie le rendez-vous à ce ticket (statut -> ARRIVED).")
    @RequiresPermission("APPOINTMENT_CHECKIN")
    @PostMapping("/{id}/check-in")
    public ResponseEntity<ApiResponse<AppointmentResponse>> checkIn(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, appointmentService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of("Ticket généré pour le rendez-vous", appointmentService.checkIn(id, currentUser.userId())));
    }

    @Operation(summary = "Annuler un rendez-vous")
    @RequiresPermission("APPOINTMENT_MANAGE")
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancel(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, appointmentService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(appointmentService.cancel(id, currentUser.userId())));
    }

    @Operation(summary = "Marquer une absence au rendez-vous", description = "CONFIRMED -> NO_SHOW.")
    @RequiresPermission("APPOINTMENT_MANAGE")
    @PatchMapping("/{id}/no-show")
    public ResponseEntity<ApiResponse<AppointmentResponse>> markNoShow(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, appointmentService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(appointmentService.markNoShow(id, currentUser.userId())));
    }
}
