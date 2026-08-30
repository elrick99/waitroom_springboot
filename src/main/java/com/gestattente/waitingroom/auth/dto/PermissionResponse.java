package com.gestattente.waitingroom.auth.dto;

import com.gestattente.waitingroom.common.enums.PermissionCategory;
import java.util.UUID;

public record PermissionResponse(UUID id, String code, PermissionCategory category, String description) {
}
