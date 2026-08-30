package com.gestattente.waitingroom.statistics.dto;

import java.util.UUID;

public record ServiceStatisticsResponse(
        UUID serviceId,
        String serviceName,
        long totalTickets,
        long servedTickets,
        double avgWaitMinutes,
        double avgServiceMinutes) {
}
