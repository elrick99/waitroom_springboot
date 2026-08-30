package com.gestattente.waitingroom.auth.dto;

import com.gestattente.waitingroom.user.dto.UserResponse;

/** Réutilisé pour la réponse de login et de refresh. */
public record AuthSessionResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user) {
}
