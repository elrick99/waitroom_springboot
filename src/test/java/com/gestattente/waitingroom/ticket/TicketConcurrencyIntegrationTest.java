package com.gestattente.waitingroom.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import com.gestattente.waitingroom.AbstractIntegrationTest;
import com.gestattente.waitingroom.auth.dto.AuthSessionResponse;
import com.gestattente.waitingroom.auth.dto.RegisterOrganizationRequest;
import com.gestattente.waitingroom.auth.service.AuthService;
import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.exception.QueueEmptyException;
import com.gestattente.waitingroom.counter.dto.CounterCreateRequest;
import com.gestattente.waitingroom.counter.dto.CounterResponse;
import com.gestattente.waitingroom.counter.service.CounterService;
import com.gestattente.waitingroom.service.dto.ServiceCreateRequest;
import com.gestattente.waitingroom.service.dto.ServiceResponse;
import com.gestattente.waitingroom.service.service.ServiceOfferingService;
import com.gestattente.waitingroom.ticket.dto.TicketCreateRequest;
import com.gestattente.waitingroom.ticket.dto.TicketResponse;
import com.gestattente.waitingroom.ticket.service.TicketService;
import com.gestattente.waitingroom.user.dto.UserCreateRequest;
import com.gestattente.waitingroom.user.dto.UserResponse;
import com.gestattente.waitingroom.user.service.UserService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Preuve en conditions réelles (PostgreSQL via Testcontainers) que le verrouillage
 * SELECT ... FOR UPDATE SKIP LOCKED empêche deux guichets d'obtenir le même ticket,
 * même sous forte contention (plusieurs agents appellent "suivant" simultanément).
 */
class TicketConcurrencyIntegrationTest extends AbstractIntegrationTest {

    private static final int COUNTER_COUNT = 5;
    private static final int TICKET_COUNT = 30;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserService userService;

    @Autowired
    private ServiceOfferingService serviceOfferingService;

    @Autowired
    private CounterService counterService;

    @Autowired
    private TicketService ticketService;

    @Test
    void concurrentCallNextAcrossMultipleCountersNeverAssignsTheSameTicketTwice() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthSessionResponse session = authService.registerOrganization(new RegisterOrganizationRequest(
                "Concurrency Test Org",
                "CONC-" + suffix,
                "UTC",
                "admin-" + suffix + "@example.com",
                "SuperSecret123",
                "Conc",
                "Admin",
                null));
        UUID organizationId = session.user().organizationId();
        UUID adminId = session.user().id();

        ServiceResponse service = serviceOfferingService.create(
                organizationId,
                adminId,
                new ServiceCreateRequest(
                        "Guichet unique", "SVC-" + suffix, null, "T", false, 3, 5, TicketResetStrategy.NONE, 1, 3, null));

        List<UUID> counterIds = new ArrayList<>();
        List<UUID> agentIds = new ArrayList<>();
        for (int i = 0; i < COUNTER_COUNT; i++) {
            UserResponse agent = userService.create(
                    organizationId,
                    adminId,
                    new UserCreateRequest(
                            "agent" + i + "-" + suffix + "@example.com", "SuperSecret123", "Agent", "N" + i, null, UserRole.AGENT));
            CounterResponse counter = counterService.create(
                    organizationId, adminId, new CounterCreateRequest("Guichet " + i, "G" + i + "-" + suffix, List.of(service.id())));
            counterService.loginAgent(counter.id(), agent.id());
            counterIds.add(counter.id());
            agentIds.add(agent.id());
        }

        for (int i = 0; i < TICKET_COUNT; i++) {
            ticketService.createManual(organizationId, adminId, new TicketCreateRequest(service.id(), "Client " + i, null, null));
        }

        ExecutorService executor = Executors.newFixedThreadPool(COUNTER_COUNT);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<List<UUID>>> futures = new ArrayList<>();

        for (int i = 0; i < COUNTER_COUNT; i++) {
            UUID counterId = counterIds.get(i);
            UUID agentId = agentIds.get(i);
            futures.add(executor.submit(() -> {
                startLatch.await();
                List<UUID> calledTicketIds = new ArrayList<>();
                while (true) {
                    try {
                        TicketResponse ticket = ticketService.callNext(counterId, agentId);
                        calledTicketIds.add(ticket.id());
                    } catch (QueueEmptyException empty) {
                        break;
                    }
                }
                return calledTicketIds;
            }));
        }

        startLatch.countDown();

        List<UUID> allCalledTicketIds = new ArrayList<>();
        for (Future<List<UUID>> future : futures) {
            allCalledTicketIds.addAll(future.get(30, TimeUnit.SECONDS));
        }
        executor.shutdown();

        Set<UUID> distinctTicketIds = new HashSet<>(allCalledTicketIds);
        assertThat(allCalledTicketIds).hasSize(TICKET_COUNT);
        assertThat(distinctTicketIds).hasSize(TICKET_COUNT);
    }
}
