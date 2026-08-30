package com.gestattente.waitingroom.counter.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record AssignServicesRequest(@NotNull List<UUID> serviceIds) {
}
