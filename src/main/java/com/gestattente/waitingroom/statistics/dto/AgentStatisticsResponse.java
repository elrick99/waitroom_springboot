package com.gestattente.waitingroom.statistics.dto;

import java.util.UUID;

public record AgentStatisticsResponse(
        UUID agentId,
        String agentName,
        long ticketsProcessed,
        double avgServiceMinutes) {
}
