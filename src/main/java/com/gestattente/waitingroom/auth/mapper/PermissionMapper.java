package com.gestattente.waitingroom.auth.mapper;

import com.gestattente.waitingroom.auth.dto.PermissionResponse;
import com.gestattente.waitingroom.auth.entity.Permission;

public final class PermissionMapper {

    private PermissionMapper() {
    }

    public static PermissionResponse toResponse(Permission entity) {
        return new PermissionResponse(entity.getId(), entity.getCode(), entity.getCategory(), entity.getDescription());
    }
}
