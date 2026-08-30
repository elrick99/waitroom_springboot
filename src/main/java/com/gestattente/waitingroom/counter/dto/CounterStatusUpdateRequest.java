package com.gestattente.waitingroom.counter.dto;

import com.gestattente.waitingroom.common.enums.CounterStatus;
import jakarta.validation.constraints.NotNull;

public record CounterStatusUpdateRequest(@NotNull CounterStatus status) {
}
