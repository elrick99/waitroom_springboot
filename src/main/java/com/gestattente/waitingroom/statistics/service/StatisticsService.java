package com.gestattente.waitingroom.statistics.service;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import com.gestattente.waitingroom.statistics.dto.AgentStatisticsResponse;
import com.gestattente.waitingroom.statistics.dto.OverviewStatisticsResponse;
import com.gestattente.waitingroom.statistics.dto.ServiceStatisticsResponse;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import com.gestattente.waitingroom.user.entity.User;
import com.gestattente.waitingroom.user.repository.UserRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Agrégation en mémoire à partir des tickets de la période demandée : plus simple et plus
 * portable que des fonctions d'agrégation JPQL sur des durées, et largement suffisant au
 * volume de tickets traité par une période (jour/semaine/mois) pour une organisation.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {

    private final TicketRepository ticketRepository;
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final UserRepository userRepository;

    public OverviewStatisticsResponse overview(UUID organizationId, Instant from, Instant to) {
        List<Ticket> tickets = ticketRepository.findByOrganizationIdAndCreatedAtBetween(organizationId, from, to);
        List<Ticket> completed = tickets.stream().filter(t -> t.getStatus() == TicketStatus.COMPLETED).toList();

        long served = completed.size();
        long cancelled = tickets.stream().filter(t -> t.getStatus() == TicketStatus.CANCELLED).count();
        long noShow = tickets.stream().filter(t -> t.getStatus() == TicketStatus.NO_SHOW).count();
        long totalWait = completed.stream().mapToLong(this::waitMinutes).sum();

        return new OverviewStatisticsResponse(
                tickets.size(),
                served,
                cancelled,
                noShow,
                average(completed, this::waitMinutes),
                average(completed, this::serviceMinutes),
                totalWait);
    }

    public List<ServiceStatisticsResponse> byService(UUID organizationId, Instant from, Instant to) {
        List<Ticket> tickets = ticketRepository.findByOrganizationIdAndCreatedAtBetween(organizationId, from, to);
        Map<UUID, List<Ticket>> byService = tickets.stream().collect(Collectors.groupingBy(Ticket::getServiceId));
        Map<UUID, String> serviceNames = serviceOfferingRepository.findAllById(byService.keySet()).stream()
                .collect(Collectors.toMap(ServiceOffering::getId, ServiceOffering::getName));

        return byService.entrySet().stream()
                .map(entry -> {
                    List<Ticket> completed = entry.getValue().stream().filter(t -> t.getStatus() == TicketStatus.COMPLETED).toList();
                    return new ServiceStatisticsResponse(
                            entry.getKey(),
                            serviceNames.get(entry.getKey()),
                            entry.getValue().size(),
                            completed.size(),
                            average(completed, this::waitMinutes),
                            average(completed, this::serviceMinutes));
                })
                .toList();
    }

    public List<AgentStatisticsResponse> byAgent(UUID organizationId, Instant from, Instant to) {
        List<Ticket> completed = ticketRepository.findByOrganizationIdAndServedByIsNotNullAndCompletedAtBetween(organizationId, from, to);
        Map<UUID, List<Ticket>> byAgent = completed.stream().collect(Collectors.groupingBy(Ticket::getServedBy));
        Map<UUID, String> agentNames = userRepository.findAllById(byAgent.keySet()).stream()
                .collect(Collectors.toMap(User::getId, u -> u.getFirstName() + " " + u.getLastName()));

        return byAgent.entrySet().stream()
                .map(entry -> new AgentStatisticsResponse(
                        entry.getKey(), agentNames.get(entry.getKey()), entry.getValue().size(), average(entry.getValue(), this::serviceMinutes)))
                .toList();
    }

    /** Résout un préréglage de période (today/yesterday/week/month) en bornes [from, to) sur le fuseau donné. */
    public Instant[] resolvePeriod(String period, String timezone) {
        ZoneId zone = ZoneId.of(timezone != null ? timezone : "UTC");
        LocalDate today = LocalDate.now(zone);
        LocalDate from;
        LocalDate toExclusive;
        switch (period) {
            case "today" -> {
                from = today;
                toExclusive = today.plusDays(1);
            }
            case "yesterday" -> {
                from = today.minusDays(1);
                toExclusive = today;
            }
            case "week" -> {
                from = today.with(DayOfWeek.MONDAY);
                toExclusive = today.plusDays(1);
            }
            case "month" -> {
                from = today.withDayOfMonth(1);
                toExclusive = today.plusDays(1);
            }
            default -> throw new IllegalArgumentException("Période inconnue : " + period);
        }
        return new Instant[] {from.atStartOfDay(zone).toInstant(), toExclusive.atStartOfDay(zone).toInstant()};
    }

    private long waitMinutes(Ticket ticket) {
        Instant reference = ticket.getStartedAt() != null ? ticket.getStartedAt() : ticket.getCalledAt();
        if (reference == null) {
            return 0;
        }
        return Duration.between(ticket.getCreatedAt(), reference).toMinutes();
    }

    private long serviceMinutes(Ticket ticket) {
        if (ticket.getStartedAt() == null || ticket.getCompletedAt() == null) {
            return 0;
        }
        return Duration.between(ticket.getStartedAt(), ticket.getCompletedAt()).toMinutes();
    }

    private double average(List<Ticket> tickets, java.util.function.ToLongFunction<Ticket> extractor) {
        return tickets.stream().mapToLong(extractor).average().orElse(0);
    }
}
