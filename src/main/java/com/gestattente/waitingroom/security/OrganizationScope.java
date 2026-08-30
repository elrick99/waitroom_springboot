package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.common.exception.ResourceNotFoundException;
import com.gestattente.waitingroom.common.exception.UnauthorizedActionException;
import java.util.UUID;

/**
 * Ne jamais faire confiance à l'organizationId envoyé par le client : un utilisateur rattaché
 * à une organisation est toujours forcé sur la sienne ; seul un SUPER_ADMIN (organizationId
 * nul dans le token) peut cibler une organisation explicite, passée en paramètre.
 */
public final class OrganizationScope {

    private OrganizationScope() {
    }

    public static UUID resolve(CurrentUser currentUser, UUID requestedOrganizationId) {
        if (currentUser.organizationId() != null) {
            return currentUser.organizationId();
        }
        if (requestedOrganizationId == null) {
            throw new UnauthorizedActionException("organizationId requis pour un accès multi-organisation");
        }
        return requestedOrganizationId;
    }

    /**
     * Vérifie qu'une ressource déjà chargée (par ID) appartient bien à l'organisation de
     * l'appelant avant de la renvoyer ou de la modifier. 404 plutôt que 403 pour ne pas
     * confirmer l'existence de la ressource dans une autre organisation.
     */
    public static void verify(CurrentUser currentUser, UUID resourceOrganizationId) {
        if (currentUser.organizationId() != null && !currentUser.organizationId().equals(resourceOrganizationId)) {
            throw new ResourceNotFoundException("Ressource introuvable");
        }
    }
}
