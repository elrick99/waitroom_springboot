package com.gestattente.waitingroom.display.mapper;

import com.gestattente.waitingroom.common.enums.DisplayStatus;
import com.gestattente.waitingroom.display.dto.DisplayCreateRequest;
import com.gestattente.waitingroom.display.dto.DisplayCreateResponse;
import com.gestattente.waitingroom.display.dto.DisplayResponse;
import com.gestattente.waitingroom.display.dto.DisplayUpdateRequest;
import com.gestattente.waitingroom.display.entity.Display;
import java.util.List;
import java.util.UUID;

public final class DisplayMapper {

    private DisplayMapper() {
    }

    public static Display toEntity(DisplayCreateRequest request, UUID organizationId, String accessTokenHash) {
        return Display.builder()
                .organizationId(organizationId)
                .name(request.name())
                .location(request.location())
                .status(DisplayStatus.OFFLINE)
                .accessTokenHash(accessTokenHash)
                .build();
    }

    public static void updateEntity(Display entity, DisplayUpdateRequest request) {
        entity.setName(request.name());
        entity.setLocation(request.location());
    }

    public static DisplayResponse toResponse(Display entity, List<UUID> serviceIds) {
        return new DisplayResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getLocation(),
                entity.getStatus(),
                serviceIds,
                entity.getLastPingAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static DisplayCreateResponse toCreateResponse(Display entity, List<UUID> serviceIds, String rawAccessToken) {
        return new DisplayCreateResponse(entity.getId(), entity.getName(), entity.getLocation(), serviceIds, rawAccessToken);
    }
}
