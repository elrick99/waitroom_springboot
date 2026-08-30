package com.gestattente.waitingroom.statistics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.service.repository.ServiceOfferingRepository;
import com.gestattente.waitingroom.statistics.dto.OverviewStatisticsResponse;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import com.gestattente.waitingroom.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StatisticsServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private ServiceOfferingRepository serviceOfferingRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private StatisticsService statisticsService;

    @Test
    void computesOverviewAggregatesOnlyFromCompletedTickets() {
        UUID organizationId = UUID.randomUUID();
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-02T00:00:00Z");
        Instant created = Instant.parse("2026-01-01T10:00:00Z");
        Instant started = created.plusSeconds(5 * 60);
        Instant completed = started.plusSeconds(10 * 60);

        Ticket completedTicket = Ticket.builder()
                .status(TicketStatus.COMPLETED)
                .createdAt(created)
                .startedAt(started)
                .completedAt(completed)
                .build();
        Ticket cancelledTicket = Ticket.builder().status(TicketStatus.CANCELLED).createdAt(created).build();
        Ticket noShowTicket = Ticket.builder().status(TicketStatus.NO_SHOW).createdAt(created).build();

        when(ticketRepository.findByOrganizationIdAndCreatedAtBetween(organizationId, from, to))
                .thenReturn(List.of(completedTicket, cancelledTicket, noShowTicket));

        OverviewStatisticsResponse result = statisticsService.overview(organizationId, from, to);

        assertThat(result.totalTickets()).isEqualTo(3);
        assertThat(result.servedTickets()).isEqualTo(1);
        assertThat(result.cancelledTickets()).isEqualTo(1);
        assertThat(result.noShowTickets()).isEqualTo(1);
        assertThat(result.avgWaitMinutes()).isEqualTo(5.0);
        assertThat(result.avgServiceMinutes()).isEqualTo(10.0);
        assertThat(result.totalWaitMinutes()).isEqualTo(5);
    }

    @Test
    void resolvesTodayPeriodToMidnightToMidnightInGivenTimezone() {
        ZoneId zone = ZoneId.of("Europe/Paris");
        Instant expectedStart = LocalDate.now(zone).atStartOfDay(zone).toInstant();

        Instant[] range = statisticsService.resolvePeriod("today", "Europe/Paris");

        assertThat(range).hasSize(2);
        assertThat(range[0]).isEqualTo(expectedStart);
        assertThat(Duration.between(range[0], range[1])).isEqualTo(Duration.ofDays(1));
    }
}
