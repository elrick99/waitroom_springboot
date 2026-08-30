package com.gestattente.waitingroom.auth.dto;

import com.gestattente.waitingroom.common.enums.UserRole;
import java.util.List;

public record RolePermissionsResponse(UserRole role, List<String> permissionCodes) {
}
