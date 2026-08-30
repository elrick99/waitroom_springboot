package com.gestattente.waitingroom.user.dto;

import com.gestattente.waitingroom.common.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UserStatusUpdateRequest(@NotNull UserStatus status) {
}
