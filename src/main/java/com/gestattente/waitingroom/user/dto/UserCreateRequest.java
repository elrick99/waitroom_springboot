package com.gestattente.waitingroom.user.dto;

import com.gestattente.waitingroom.common.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** organizationId n'est jamais accepté ici : il est dérivé de l'utilisateur authentifié côté service. */
public record UserCreateRequest(
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Size(max = 30) String phone,
        @NotNull UserRole role) {
}
