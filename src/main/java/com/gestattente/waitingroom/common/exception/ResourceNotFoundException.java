package com.gestattente.waitingroom.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String entityName, Object id) {
        super(entityName.toUpperCase() + "_NOT_FOUND", HttpStatus.NOT_FOUND, entityName + " introuvable : " + id);
    }

    public ResourceNotFoundException(String message) {
        super("RESOURCE_NOT_FOUND", HttpStatus.NOT_FOUND, message);
    }
}
