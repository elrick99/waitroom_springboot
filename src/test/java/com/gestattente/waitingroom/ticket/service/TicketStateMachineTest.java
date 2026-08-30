package com.gestattente.waitingroom.ticket.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gestattente.waitingroom.common.enums.TicketStatus;
import com.gestattente.waitingroom.common.exception.InvalidTicketStateException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TicketStateMachineTest {

    @ParameterizedTest
    @CsvSource({
        "WAITING, CALLED",
        "WAITING, CANCELLED",
        "CALLED, IN_SERVICE",
        "CALLED, NO_SHOW",
        "CALLED, CANCELLED",
        "CALLED, WAITING",
        "CALLED, CALLED",
        "IN_SERVICE, COMPLETED",
        "IN_SERVICE, CANCELLED",
        "IN_SERVICE, WAITING"
    })
    void allowsValidTransitions(TicketStatus from, TicketStatus to) {
        assertThatCode(() -> TicketStateMachine.ensureTransition(from, to)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({
        "WAITING, IN_SERVICE",
        "WAITING, COMPLETED",
        "WAITING, NO_SHOW",
        "IN_SERVICE, CALLED",
        "IN_SERVICE, NO_SHOW",
        "COMPLETED, WAITING",
        "CANCELLED, WAITING",
        "NO_SHOW, WAITING",
        "COMPLETED, CALLED",
        "CANCELLED, CALLED"
    })
    void rejectsInvalidTransitions(TicketStatus from, TicketStatus to) {
        assertThatThrownBy(() -> TicketStateMachine.ensureTransition(from, to))
                .isInstanceOf(InvalidTicketStateException.class);
    }
}
