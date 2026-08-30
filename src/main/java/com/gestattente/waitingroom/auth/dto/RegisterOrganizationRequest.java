package com.gestattente.waitingroom.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inscription d'un nouvel établissement accompagnée de la création de son premier compte ADMIN. */
public record RegisterOrganizationRequest(
        @NotBlank @Size(max = 150) String organizationName,
        @NotBlank @Size(max = 30) String organizationCode,
        @Size(max = 50) String timezone,
        @NotBlank @Email @Size(max = 150) String adminEmail,
        @NotBlank @Size(min = 8, max = 100) String adminPassword,
        @NotBlank @Size(max = 100) String adminFirstName,
        @NotBlank @Size(max = 100) String adminLastName,
        @Size(max = 30) String adminPhone) {
}
