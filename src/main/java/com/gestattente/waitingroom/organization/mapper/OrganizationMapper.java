package com.gestattente.waitingroom.organization.mapper;

import com.gestattente.waitingroom.organization.dto.OrganizationCreateRequest;
import com.gestattente.waitingroom.organization.dto.OrganizationResponse;
import com.gestattente.waitingroom.organization.dto.OrganizationUpdateRequest;
import com.gestattente.waitingroom.organization.entity.Organization;

public final class OrganizationMapper {

    private OrganizationMapper() {
    }

    public static Organization toEntity(OrganizationCreateRequest request) {
        return Organization.builder()
                .name(request.name())
                .code(request.code())
                .description(request.description())
                .email(request.email())
                .phone(request.phone())
                .address(request.address())
                .city(request.city())
                .country(request.country())
                .timezone(request.timezone() != null ? request.timezone() : "UTC")
                .logoUrl(request.logoUrl())
                .build();
    }

    public static void updateEntity(Organization entity, OrganizationUpdateRequest request) {
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setEmail(request.email());
        entity.setPhone(request.phone());
        entity.setAddress(request.address());
        entity.setCity(request.city());
        entity.setCountry(request.country());
        if (request.timezone() != null) {
            entity.setTimezone(request.timezone());
        }
        entity.setLogoUrl(request.logoUrl());
    }

    public static OrganizationResponse toResponse(Organization entity) {
        return new OrganizationResponse(
                entity.getId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getAddress(),
                entity.getCity(),
                entity.getCountry(),
                entity.getTimezone(),
                entity.getLogoUrl(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
