package com.gestattente.waitingroom.service.mapper;

import com.gestattente.waitingroom.common.enums.ServiceStatus;
import com.gestattente.waitingroom.service.dto.ServiceCreateRequest;
import com.gestattente.waitingroom.service.dto.ServiceResponse;
import com.gestattente.waitingroom.service.dto.ServiceUpdateRequest;
import com.gestattente.waitingroom.service.entity.ServiceOffering;
import java.util.UUID;

public final class ServiceMapper {

    private ServiceMapper() {
    }

    public static ServiceOffering toEntity(ServiceCreateRequest request, UUID organizationId) {
        return ServiceOffering.builder()
                .organizationId(organizationId)
                .name(request.name())
                .code(request.code())
                .description(request.description())
                .prefix(request.prefix())
                .status(ServiceStatus.ACTIVE)
                .priorityEnabled(request.priorityEnabled())
                .priorityRatio(request.priorityRatio())
                .estimatedServiceTime(request.estimatedServiceTime())
                .ticketResetStrategy(request.ticketResetStrategy())
                .ticketStartNumber(request.ticketStartNumber())
                .ticketNumberPadding(request.ticketNumberPadding())
                .noShowTimeoutSeconds(request.noShowTimeoutSeconds())
                .build();
    }

    public static void updateEntity(ServiceOffering entity, ServiceUpdateRequest request) {
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setPriorityEnabled(request.priorityEnabled());
        entity.setPriorityRatio(request.priorityRatio());
        entity.setEstimatedServiceTime(request.estimatedServiceTime());
        entity.setTicketResetStrategy(request.ticketResetStrategy());
        entity.setTicketStartNumber(request.ticketStartNumber());
        entity.setTicketNumberPadding(request.ticketNumberPadding());
        entity.setNoShowTimeoutSeconds(request.noShowTimeoutSeconds());
    }

    public static ServiceResponse toResponse(ServiceOffering entity) {
        return new ServiceResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getPrefix(),
                entity.getStatus(),
                entity.getPriorityEnabled(),
                entity.getPriorityRatio(),
                entity.getEstimatedServiceTime(),
                entity.getTicketResetStrategy(),
                entity.getTicketStartNumber(),
                entity.getTicketNumberPadding(),
                entity.getNoShowTimeoutSeconds(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
