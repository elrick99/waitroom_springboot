package com.gestattente.waitingroom.service.dto;

import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** "code" et "prefix" sont immuables après création (utilisés dans la numérotation des tickets). */
public record ServiceUpdateRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,
        boolean priorityEnabled,
        @Min(1) int priorityRatio,
        @Positive int estimatedServiceTime,
        @NotNull TicketResetStrategy ticketResetStrategy,
        @Min(0) int ticketStartNumber,
        @Min(1) int ticketNumberPadding,
        @Positive Integer noShowTimeoutSeconds) {
}
