package com.gestattente.waitingroom.counter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CounterCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 30) String code,
        @NotNull List<UUID> serviceIds) {
}
