package com.gestattente.waitingroom.user.dto;

import com.gestattente.waitingroom.common.enums.UserRole;
import jakarta.validation.constraints.NotNull;

public record UserRoleUpdateRequest(@NotNull UserRole role) {
}
