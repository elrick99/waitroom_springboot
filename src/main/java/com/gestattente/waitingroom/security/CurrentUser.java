package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.common.enums.UserRole;
import java.util.UUID;

/** Principal Spring Security porté par le JWT — jamais construit à partir d'un ID fourni par le client. */
public record CurrentUser(UUID userId, UUID organizationId, UserRole role, String email) {
}
