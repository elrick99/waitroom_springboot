package com.gestattente.waitingroom.audit.controller;

import com.gestattente.waitingroom.audit.dto.AuditLogResponse;
import com.gestattente.waitingroom.audit.service.AuditLogService;
import com.gestattente.waitingroom.common.response.PageResponse;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Audit", description = "Journal des actions importantes (création/modification/suppression, connexions, cycle de vie des tickets)")
@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    @Operation(summary = "Consulter le journal d'audit", description = "Filtrable par action, type d'entité et plage de dates, paginé.")
    @RequiresPermission("AUDIT_VIEW")
    @GetMapping
    public ResponseEntity<PageResponse<AuditLogResponse>> list(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @Parameter(description = "Ex: TICKET_CREATED, USER_LOGIN, SERVICE_CREATED...") @RequestParam(required = false) String action,
            @Parameter(description = "Ex: Ticket, User, ServiceOffering...") @RequestParam(required = false) String entityType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            Pageable pageable) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        return ResponseEntity.ok(PageResponse.of(auditLogService.list(scopedOrganizationId, action, entityType, from, to, pageable)));
    }
}
