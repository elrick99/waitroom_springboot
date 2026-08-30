package com.gestattente.waitingroom.user.dto;

import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.common.enums.UserStatus;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        UUID organizationId,
        String email,
        String firstName,
        String lastName,
        String phone,
        UserRole role,
        UserStatus status,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt) {
}
