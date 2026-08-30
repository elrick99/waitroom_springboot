package com.gestattente.waitingroom.appointment.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record AppointmentCreateRequest(
        @NotNull UUID serviceId,
        @NotBlank @Size(max = 150) String customerName,
        @NotBlank @Size(max = 30) String customerPhone,
        @Email @Size(max = 150) String customerEmail,
        @NotNull @Future Instant scheduledAt,
        @Size(max = 500) String notes) {
}
