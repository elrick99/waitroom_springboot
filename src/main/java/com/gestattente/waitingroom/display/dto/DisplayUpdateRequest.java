package com.gestattente.waitingroom.display.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record DisplayUpdateRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 150) String location,
        @NotNull List<UUID> serviceIds) {
}
