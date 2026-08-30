package com.gestattente.waitingroom.common.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedActionException extends BusinessException {

    public UnauthorizedActionException(String message) {
        super("UNAUTHORIZED_ACTION", HttpStatus.FORBIDDEN, message);
    }
}
