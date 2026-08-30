package com.gestattente.waitingroom.service.dto;

import com.gestattente.waitingroom.common.enums.ServiceStatus;
import jakarta.validation.constraints.NotNull;

public record ServiceStatusUpdateRequest(@NotNull ServiceStatus status) {
}
