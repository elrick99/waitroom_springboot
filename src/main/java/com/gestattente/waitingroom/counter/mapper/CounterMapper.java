package com.gestattente.waitingroom.counter.mapper;

import com.gestattente.waitingroom.common.enums.CounterStatus;
import com.gestattente.waitingroom.counter.dto.CounterCreateRequest;
import com.gestattente.waitingroom.counter.dto.CounterResponse;
import com.gestattente.waitingroom.counter.dto.CounterUpdateRequest;
import com.gestattente.waitingroom.counter.entity.Counter;
import java.util.List;
import java.util.UUID;

public final class CounterMapper {

    private CounterMapper() {
    }

    public static Counter toEntity(CounterCreateRequest request, UUID organizationId) {
        return Counter.builder()
                .organizationId(organizationId)
                .name(request.name())
                .code(request.code())
                .status(CounterStatus.OFFLINE)
                .build();
    }

    public static void updateEntity(Counter entity, CounterUpdateRequest request) {
        entity.setName(request.name());
    }

    public static CounterResponse toResponse(Counter entity, List<UUID> serviceIds) {
        return new CounterResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCurrentAgentId(),
                serviceIds,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
