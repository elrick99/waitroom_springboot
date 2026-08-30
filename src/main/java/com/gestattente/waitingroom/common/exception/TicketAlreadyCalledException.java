package com.gestattente.waitingroom.common.exception;

import org.springframework.http.HttpStatus;

public class TicketAlreadyCalledException extends BusinessException {

    public TicketAlreadyCalledException(String message) {
        super("TICKET_ALREADY_CALLED", HttpStatus.CONFLICT, message);
    }
}
