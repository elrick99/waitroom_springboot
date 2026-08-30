package com.gestattente.waitingroom.security;

import java.security.SecureRandom;
import java.util.Base64;

/** Génère des tokens opaques aléatoires (refresh token, reset password, device token d'écran). */
public final class SecureTokenGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private SecureTokenGenerator() {
    }

    public static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return ENCODER.encodeToString(bytes);
    }
}
