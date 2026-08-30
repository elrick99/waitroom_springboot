package com.gestattente.waitingroom.user.mapper;

import com.gestattente.waitingroom.common.enums.UserStatus;
import com.gestattente.waitingroom.user.dto.UserCreateRequest;
import com.gestattente.waitingroom.user.dto.UserResponse;
import com.gestattente.waitingroom.user.dto.UserUpdateRequest;
import com.gestattente.waitingroom.user.entity.User;
import java.util.UUID;

public final class UserMapper {

    private UserMapper() {
    }

    public static User toEntity(UserCreateRequest request, UUID organizationId, String passwordHash) {
        return User.builder()
                .organizationId(organizationId)
                .email(request.email())
                .passwordHash(passwordHash)
                .firstName(request.firstName())
                .lastName(request.lastName())
                .phone(request.phone())
                .role(request.role())
                .status(UserStatus.ACTIVE)
                .build();
    }

    public static void updateEntity(User entity, UserUpdateRequest request) {
        entity.setFirstName(request.firstName());
        entity.setLastName(request.lastName());
        entity.setPhone(request.phone());
    }

    public static UserResponse toResponse(User entity) {
        return new UserResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getEmail(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getPhone(),
                entity.getRole(),
                entity.getStatus(),
                entity.getLastLoginAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
