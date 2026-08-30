package com.gestattente.waitingroom.service.dto;

import com.gestattente.waitingroom.common.enums.TicketResetStrategy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ServiceCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 30) String code,
        @Size(max = 500) String description,
        @NotBlank @Size(max = 10) String prefix,
        boolean priorityEnabled,
        @Min(1) int priorityRatio,
        @Positive int estimatedServiceTime,
        @NotNull TicketResetStrategy ticketResetStrategy,
        @Min(0) int ticketStartNumber,
        @Min(1) int ticketNumberPadding,
        @Positive Integer noShowTimeoutSeconds) {
}
