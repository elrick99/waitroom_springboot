package com.gestattente.waitingroom.ticket.controller;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.counter.service.CounterService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import com.gestattente.waitingroom.ticket.dto.TicketCreateRequest;
import com.gestattente.waitingroom.ticket.dto.TicketResponse;
import com.gestattente.waitingroom.ticket.dto.TicketStatusResponse;
import com.gestattente.waitingroom.ticket.dto.TicketTransferRequest;
import com.gestattente.waitingroom.ticket.service.TicketService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tickets", description = "Cycle de vie complet du ticket : création, appel, prise en charge, transfert, clôture")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final CounterService counterService;

    @Operation(summary = "Créer un ticket manuellement", description = "Utilisé par une borne ou un réceptionniste. La priorité par défaut est NORMAL.")
    @RequiresPermission("TICKET_CREATE")
    @PostMapping("/tickets")
    public ResponseEntity<ApiResponse<TicketResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Valid @RequestBody TicketCreateRequest request) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        TicketResponse created = ticketService.createManual(scopedOrganizationId, currentUser.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of("Ticket créé avec succès", created));
    }

    @Operation(summary = "Lister les tickets", description = "Filtrable par service et statut, paginé.")
    @RequiresPermission("TICKET_VIEW")
    @GetMapping("/tickets")
    public ResponseEntity<PageResponse<TicketResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) TicketStatus status,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(ticketService.list(scopedOrganizationId, serviceId, status, pageable)));
    }

    @Operation(summary = "Consulter un ticket")
    @RequiresPermission("TICKET_VIEW")
    @GetMapping("/tickets/{id}")
    public ResponseEntity<ApiResponse<TicketResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        TicketResponse response = ticketService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Statut d'un ticket (vue client)", description = "Numéro, position, personnes devant, temps d'attente estimé — pensé pour l'affichage client.")
    @RequiresPermission("TICKET_VIEW")
    @GetMapping("/tickets/{id}/status")
    public ResponseEntity<ApiResponse<TicketStatusResponse>> status(
            @AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.getStatus(id)));
    }

    @Operation(
            summary = "Appeler un ticket précis (override manuel)",
            description = "Dérogation au FIFO/priorité automatique, réservée à un usage exceptionnel (MANAGER/ADMIN). "
                    + "Le flux normal d'un agent passe par POST /counters/{counterId}/call-next.")
    @RequiresPermission("TICKET_CALL")
    @PostMapping("/tickets/{id}/call")
    public ResponseEntity<ApiResponse<TicketResponse>> call(
            @PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser, @RequestParam UUID counterId) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        OrganizationScope.verify(currentUser, counterService.get(counterId).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.callSpecific(id, counterId, currentUser.userId())));
    }

    @Operation(summary = "Rappeler le ticket en cours", description = "Republie l'appel sans changer de statut ; réservé à l'agent qui traite ce ticket.")
    @RequiresPermission("TICKET_RECALL")
    @PostMapping("/tickets/{id}/recall")
    public ResponseEntity<ApiResponse<TicketResponse>> recall(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.recall(id, currentUser.userId())));
    }

    @Operation(summary = "Démarrer la prise en charge", description = "CALLED -> IN_SERVICE.")
    @RequiresPermission("TICKET_START")
    @PostMapping("/tickets/{id}/start")
    public ResponseEntity<ApiResponse<TicketResponse>> start(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.start(id, currentUser.userId())));
    }

    @Operation(summary = "Terminer un ticket", description = "IN_SERVICE -> COMPLETED. Libère le guichet.")
    @RequiresPermission("TICKET_COMPLETE")
    @PostMapping("/tickets/{id}/complete")
    public ResponseEntity<ApiResponse<TicketResponse>> complete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.complete(id, currentUser.userId())));
    }

    @Operation(summary = "Annuler un ticket", description = "Possible depuis WAITING, CALLED ou IN_SERVICE.")
    @RequiresPermission("TICKET_CANCEL")
    @PostMapping("/tickets/{id}/cancel")
    public ResponseEntity<ApiResponse<TicketResponse>> cancel(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.cancel(id, currentUser.userId())));
    }

    @Operation(summary = "Marquer un ticket absent", description = "CALLED -> NO_SHOW. Peut aussi être déclenché automatiquement par le service si le délai configuré du service est dépassé.")
    @RequiresPermission("TICKET_NO_SHOW")
    @PostMapping("/tickets/{id}/no-show")
    public ResponseEntity<ApiResponse<TicketResponse>> noShow(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.markNoShow(id, currentUser.userId())));
    }

    @Operation(
            summary = "Transférer un ticket vers un autre service",
            description = "Le ticket conserve son identifiant et son numéro ; l'historique complet des services traversés est "
                    + "conservé séparément. Le ticket repasse en WAITING dans la file cible.")
    @RequiresPermission("TICKET_TRANSFER")
    @PostMapping("/tickets/{id}/transfer")
    public ResponseEntity<ApiResponse<TicketResponse>> transfer(
            @PathVariable UUID id,
            @AuthenticationPrincipal CurrentUser currentUser,
            @Valid @RequestBody TicketTransferRequest request) {
        OrganizationScope.verify(currentUser, ticketService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.transfer(id, currentUser.userId(), request)));
    }

    @Operation(
            summary = "Appeler le prochain ticket",
            description = "Point d'entrée principal d'un agent : sélection automatique et verrouillée (URGENT > PRIORITY dû > FIFO) "
                    + "parmi les services compatibles avec ce guichet. Retourne 404 (QUEUE_EMPTY) si aucun ticket n'est éligible.")
    @RequiresPermission("TICKET_CALL")
    @PostMapping("/counters/{counterId}/call-next")
    public ResponseEntity<ApiResponse<TicketResponse>> callNext(
            @PathVariable UUID counterId, @AuthenticationPrincipal CurrentUser currentUser) {
        OrganizationScope.verify(currentUser, counterService.get(counterId).organizationId());
        return ResponseEntity.ok(ApiResponse.of(ticketService.callNext(counterId, currentUser.userId())));
    }
}
