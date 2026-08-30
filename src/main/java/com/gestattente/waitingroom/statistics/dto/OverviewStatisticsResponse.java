package com.gestattente.waitingroom.statistics.dto;

public record OverviewStatisticsResponse(
        long totalTickets,
        long servedTickets,
        long cancelledTickets,
        long noShowTickets,
        double avgWaitMinutes,
        double avgServiceMinutes,
        long totalWaitMinutes) {
}
