package com.gestattente.waitingroom.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidTicketStateException extends BusinessException {

    public InvalidTicketStateException(String message) {
        super("INVALID_TICKET_STATE", HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
