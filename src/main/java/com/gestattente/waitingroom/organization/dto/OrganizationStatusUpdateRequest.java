package com.gestattente.waitingroom.organization.dto;

import com.gestattente.waitingroom.common.enums.OrganizationStatus;
import jakarta.validation.constraints.NotNull;

public record OrganizationStatusUpdateRequest(@NotNull OrganizationStatus status) {
}
