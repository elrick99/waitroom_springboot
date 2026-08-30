package com.gestattente.waitingroom.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import com.gestattente.waitingroom.organization.entity.Organization;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import com.gestattente.waitingroom.ticket.entity.TicketSequence;
import com.gestattente.waitingroom.ticket.repository.TicketSequenceRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketNumberGeneratorServiceTest {

    @Mock
    private TicketSequenceRepository ticketSequenceRepository;

    @InjectMocks
    private TicketNumberGeneratorService generator;

    @Test
    void generatesSequentialZeroPaddedTicketNumbers() {
        ServiceOffering service = ServiceOffering.builder()
                .organizationId(UUID.randomUUID())
                .prefix("C")
                .ticketStartNumber(1)
                .ticketNumberPadding(3)
                .ticketResetStrategy(TicketResetStrategy.DAILY)
                .build();
        Organization organization = Organization.builder().timezone("Europe/Paris").build();

        TicketSequence sequence = TicketSequence.builder().lastNumber(0).build();
        when(ticketSequenceRepository.lockByServiceIdAndPeriodKey(any(), any())).thenReturn(Optional.of(sequence));
        when(ticketSequenceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        String first = generator.generateNext(service, organization);
        String second = generator.generateNext(service, organization);
        String third = generator.generateNext(service, organization);

        assertThat(first).isEqualTo("C-001");
        assertThat(second).isEqualTo("C-002");
        assertThat(third).isEqualTo("C-003");
    }

    @Test
    void respectsConfiguredStartNumberAndPadding() {
        ServiceOffering service = ServiceOffering.builder()
                .organizationId(UUID.randomUUID())
                .prefix("A")
                .ticketStartNumber(50)
                .ticketNumberPadding(4)
                .ticketResetStrategy(TicketResetStrategy.NONE)
                .build();
        Organization organization = Organization.builder().timezone("UTC").build();

        // Simule la création initiale de la séquence : last_number = ticketStartNumber - 1 = 49.
        TicketSequence sequence = TicketSequence.builder().lastNumber(49).build();
        when(ticketSequenceRepository.lockByServiceIdAndPeriodKey(any(), eq("ALL"))).thenReturn(Optional.of(sequence));
        when(ticketSequenceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        String ticketNumber = generator.generateNext(service, organization);

        assertThat(ticketNumber).isEqualTo("A-0050");
    }

    @Test
    void computesDailyPeriodKeyFromOrganizationTimezone() {
        ServiceOffering service = ServiceOffering.builder()
                .organizationId(UUID.randomUUID())
                .prefix("C")
                .ticketStartNumber(1)
                .ticketNumberPadding(3)
                .ticketResetStrategy(TicketResetStrategy.DAILY)
                .build();
        Organization organization = Organization.builder().timezone("Europe/Paris").build();

        when(ticketSequenceRepository.lockByServiceIdAndPeriodKey(any(), any()))
                .thenReturn(Optional.of(TicketSequence.builder().lastNumber(0).build()));
        when(ticketSequenceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        generator.generateNext(service, organization);

        ArgumentCaptor<String> periodKeyCaptor = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(ticketSequenceRepository)
                .ensureExists(any(), any(), periodKeyCaptor.capture(), anyInt());
        assertThat(periodKeyCaptor.getValue()).isEqualTo(LocalDate.now(ZoneId.of("Europe/Paris")).toString());
    }
}
