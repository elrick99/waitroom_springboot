package com.gestattente.waitingroom.organization.dto;

import com.gestattente.waitingroom.common.enums.OrganizationStatus;
import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String code,
        String description,
        String email,
        String phone,
        String address,
        String city,
        String country,
        String timezone,
        String logoUrl,
        OrganizationStatus status,
        Instant createdAt,
        Instant updatedAt) {
}
