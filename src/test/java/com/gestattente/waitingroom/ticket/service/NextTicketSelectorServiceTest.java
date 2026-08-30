package com.gestattente.waitingroom.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gestattente.waitingroom.common.enums.TicketPriority;
import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.ticket.entity.Ticket;
import com.gestattente.waitingroom.ticket.repository.TicketRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NextTicketSelectorServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @InjectMocks
    private NextTicketSelectorService selector;

    @Test
    void selectsUrgentTicketBeforeAnythingElse() {
        UUID serviceId = UUID.randomUUID();
        Ticket urgent = Ticket.builder().priority(TicketPriority.URGENT).build();
        when(ticketRepository.lockOldestWaitingByPriority(
                        eq(List.of(serviceId)), eq(TicketStatus.WAITING), eq(TicketPriority.URGENT), any()))
                .thenReturn(List.of(urgent));

        Optional<Ticket> result = selector.selectNext(List.of(serviceId), Map.of());

        assertThat(result).contains(urgent);
        // Un ticket URGENT est décisif : aucune requête supplémentaire (priorité "due" ou FIFO) ne doit être exécutée.
        verify(ticketRepository, never()).lockNextEligible(any(), any(), any());
        verify(ticketRepository, never())
                .lockOldestWaitingByPriority(any(), any(), eq(TicketPriority.PRIORITY), any());
    }

    @Test
    void fallsBackToGlobalFifoWhenNoUrgentAndPriorityNotEnabled() {
        UUID serviceId = UUID.randomUUID();
        ServiceOffering service = ServiceOffering.builder().priorityEnabled(false).build();
        Ticket normal = Ticket.builder().priority(TicketPriority.NORMAL).build();

        when(ticketRepository.lockOldestWaitingByPriority(any(), any(), eq(TicketPriority.URGENT), any()))
                .thenReturn(List.of());
        when(ticketRepository.lockNextEligible(eq(List.of(serviceId)), eq(TicketStatus.WAITING), any()))
                .thenReturn(List.of(normal));

        Optional<Ticket> result = selector.selectNext(List.of(serviceId), Map.of(serviceId, service));

        assertThat(result).contains(normal);
    }

    @Test
    void selectsPriorityTicketOnceItsRatioQuotaIsReached() {
        UUID serviceId = UUID.randomUUID();
        ServiceOffering service = ServiceOffering.builder().priorityEnabled(true).priorityRatio(2).build();
        Ticket priorityTicket = Ticket.builder().priority(TicketPriority.PRIORITY).build();

        when(ticketRepository.lockOldestWaitingByPriority(any(), any(), eq(TicketPriority.URGENT), any()))
                .thenReturn(List.of());
        when(ticketRepository.existsByServiceIdAndStatusAndPriority(serviceId, TicketStatus.WAITING, TicketPriority.PRIORITY))
                .thenReturn(true);
        when(ticketRepository.findTopByServiceIdAndPriorityAndCalledAtIsNotNullOrderByCalledAtDesc(
                        serviceId, TicketPriority.PRIORITY))
                .thenReturn(Optional.empty());
        when(ticketRepository.countByServiceIdAndPriorityAndCalledAtAfter(
                        eq(serviceId), eq(TicketPriority.NORMAL), eq(Instant.EPOCH)))
                .thenReturn(2L);
        when(ticketRepository.lockOldestWaitingByPriority(
                        eq(List.of(serviceId)), eq(TicketStatus.WAITING), eq(TicketPriority.PRIORITY), any()))
                .thenReturn(List.of(priorityTicket));

        Optional<Ticket> result = selector.selectNext(List.of(serviceId), Map.of(serviceId, service));

        assertThat(result).contains(priorityTicket);
    }

    @Test
    void doesNotPromotePriorityTicketBeforeItsRatioQuotaIsReached() {
        UUID serviceId = UUID.randomUUID();
        ServiceOffering service = ServiceOffering.builder().priorityEnabled(true).priorityRatio(3).build();
        Ticket normal = Ticket.builder().priority(TicketPriority.NORMAL).build();

        when(ticketRepository.lockOldestWaitingByPriority(any(), any(), eq(TicketPriority.URGENT), any()))
                .thenReturn(List.of());
        when(ticketRepository.existsByServiceIdAndStatusAndPriority(serviceId, TicketStatus.WAITING, TicketPriority.PRIORITY))
                .thenReturn(true);
        when(ticketRepository.findTopByServiceIdAndPriorityAndCalledAtIsNotNullOrderByCalledAtDesc(
                        serviceId, TicketPriority.PRIORITY))
                .thenReturn(Optional.empty());
        when(ticketRepository.countByServiceIdAndPriorityAndCalledAtAfter(
                        eq(serviceId), eq(TicketPriority.NORMAL), eq(Instant.EPOCH)))
                .thenReturn(1L); // < priorityRatio(3) : pas encore "due"
        when(ticketRepository.lockNextEligible(eq(List.of(serviceId)), eq(TicketStatus.WAITING), any()))
                .thenReturn(List.of(normal));

        Optional<Ticket> result = selector.selectNext(List.of(serviceId), Map.of(serviceId, service));

        assertThat(result).contains(normal);
        verify(ticketRepository, never())
                .lockOldestWaitingByPriority(any(), any(), eq(TicketPriority.PRIORITY), any());
    }
}
