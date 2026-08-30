package com.gestattente.waitingroom.queue.controller;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.queue.dto.QueueResponse;
import com.gestattente.waitingroom.queue.service.QueueService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import com.gestattente.waitingroom.ticket.dto.TicketResponse;
import com.gestattente.waitingroom.ticket.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Queues", description = "Files d'attente — une par service (relation 1:1)")
@RestController
@RequestMapping("/api/v1/queues")
@RequiredArgsConstructor
public class QueueController {

    private final QueueService queueService;
    private final TicketService ticketService;

    @Operation(summary = "Lister les files de l'organisation")
    @RequiresPermission("QUEUE_VIEW")
    @GetMapping
    public ResponseEntity<ApiResponse<List<QueueResponse>>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(ApiResponse.of(queueService.list(scopedOrganizationId)));
    }

    @Operation(summary = "Consulter une file")
    @RequiresPermission("QUEUE_VIEW")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<QueueResponse>> get(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        QueueResponse response = queueService.get(id);
        OrganizationScope.verify(currentUser, response.organizationId());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @Operation(summary = "Lister les tickets d'une file", description = "Filtrable par statut (défaut : WAITING), paginé.")
    @RequiresPermission("QUEUE_VIEW")
    @GetMapping("/{id}/tickets")
    public ResponseEntity<PageResponse<TicketResponse>> tickets(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "WAITING") TicketStatus status,
            Pageable pageable) {
        OrganizationScope.verify(currentUser, queueService.get(id).organizationId());
        return ResponseEntity.ok(PageResponse.of(ticketService.listByQueue(id, status, pageable)));
    }

    @Operation(summary = "Mettre une file en pause")
    @RequiresPermission("QUEUE_MANAGE")
    @PatchMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<QueueResponse>> pause(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, queueService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(queueService.pause(id, currentUser.userId())));
    }

    @Operation(summary = "Reprendre une file")
    @RequiresPermission("QUEUE_MANAGE")
    @PatchMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<QueueResponse>> resume(@AuthenticationPrincipal CurrentUser currentUser, @PathVariable UUID id) {
        OrganizationScope.verify(currentUser, queueService.get(id).organizationId());
        return ResponseEntity.ok(ApiResponse.of(queueService.resume(id, currentUser.userId())));
    }
}
