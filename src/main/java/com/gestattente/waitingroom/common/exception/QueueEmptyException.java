package com.gestattente.waitingroom.common.exception;

import org.springframework.http.HttpStatus;

public class QueueEmptyException extends BusinessException {

    public QueueEmptyException(String message) {
        super("QUEUE_EMPTY", HttpStatus.NOT_FOUND, message);
    }
}
