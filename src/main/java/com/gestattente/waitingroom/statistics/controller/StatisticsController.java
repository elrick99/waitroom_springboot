package com.gestattente.waitingroom.statistics.controller;

import com.gestattente.waitingroom.common.exception.BadRequestException;
import com.gestattente.waitingroom.common.response.ApiResponse;
import com.gestattente.waitingroom.organization.service.OrganizationService;
import com.gestattente.waitingroom.security.CurrentUser;
import com.gestattente.waitingroom.security.OrganizationScope;
import com.gestattente.waitingroom.security.RequiresPermission;
import com.gestattente.waitingroom.statistics.dto.AgentStatisticsResponse;
import com.gestattente.waitingroom.statistics.dto.OverviewStatisticsResponse;
import com.gestattente.waitingroom.statistics.dto.ServiceStatisticsResponse;
import com.gestattente.waitingroom.statistics.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Statistics", description = "Statistiques globales, par service, par agent — filtrables par période")
@RestController
@RequestMapping("/api/v1/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;
    private final OrganizationService organizationService;

    @Operation(
            summary = "Statistiques globales",
            description = "Tickets totaux/servis/annulés/absents, temps d'attente et de service moyens. "
                    + "period=today|yesterday|week|month résout automatiquement les bornes (fuseau de l'organisation) ; "
                    + "sinon (ou period=custom) from/to sont requis (ISO-8601).")
    @RequiresPermission("STATISTICS_VIEW")
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<OverviewStatisticsResponse>> overview(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        Instant[] range = resolveRange(scopedOrganizationId, period, from, to);
        return ResponseEntity.ok(ApiResponse.of(statisticsService.overview(scopedOrganizationId, range[0], range[1])));
    }

    @Operation(summary = "Statistiques par service", description = "Mêmes filtres de période que /overview.")
    @RequiresPermission("STATISTICS_VIEW")
    @GetMapping("/by-service")
    public ResponseEntity<ApiResponse<List<ServiceStatisticsResponse>>> byService(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Parameter(description = "Requis uniquement pour un SUPER_ADMIN") @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        Instant[] range = resolveRange(scopedOrganizationId, period, from, to);
        return ResponseEntity.ok(ApiResponse.of(statisticsService.byService(scopedOrganizationId, range[0], range[1])));
    }

    @Operation(summary = "Statistiques par agent", description = "Mêmes filtres de période que /overview.")
    @RequiresPermission("STATISTICS_VIEW")
    @GetMapping("/by-agent")
    public ResponseEntity<ApiResponse<List<AgentStatisticsResponse>>> byAgent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        UUID scopedOrganizationId = OrganizationScope.resolve(currentUser, organizationId);
        Instant[] range = resolveRange(scopedOrganizationId, period, from, to);
        return ResponseEntity.ok(ApiResponse.of(statisticsService.byAgent(scopedOrganizationId, range[0], range[1])));
    }

    /** period=today|yesterday|week|month resout automatiquement les bornes ; sinon from/to (custom) sont requis. */
    private Instant[] resolveRange(UUID organizationId, String period, Instant from, Instant to) {
        if (period != null && !period.equalsIgnoreCase("custom")) {
            String timezone = organizationService.get(organizationId).timezone();
            return statisticsService.resolvePeriod(period, timezone);
        }
        if (from == null || to == null) {
            throw new BadRequestException("Les paramètres 'from' et 'to' sont requis pour une période personnalisée");
        }
        return new Instant[] {from, to};
    }
}
