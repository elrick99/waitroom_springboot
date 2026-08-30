package com.gestattente.waitingroom.organization.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "code" est immuable après création (identifiant utilisé ailleurs) et n'est donc pas modifiable ici. */
public record OrganizationUpdateRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,
        @Email @Size(max = 150) String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String address,
        @Size(max = 100) String city,
        @Size(max = 100) String country,
        @Size(max = 50) String timezone,
        @Size(max = 500) String logoUrl) {
}
