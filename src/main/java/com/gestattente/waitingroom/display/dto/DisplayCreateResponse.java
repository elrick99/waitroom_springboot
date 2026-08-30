package com.gestattente.waitingroom.display.dto;

import java.util.List;
import java.util.UUID;

/** accessToken n'est révélé qu'une seule fois, à la création (seul son hash est conservé en base). */
public record DisplayCreateResponse(
        UUID id,
        String name,
        String location,
        List<UUID> serviceIds,
        String accessToken) {
}
