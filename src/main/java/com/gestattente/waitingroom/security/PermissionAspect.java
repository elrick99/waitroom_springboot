package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.auth.service.PermissionService;
import com.gestattente.waitingroom.common.exception.UnauthorizedActionException;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Résout la matrice RBAC dynamique (défauts globaux, surcharges par organisation) pour chaque
 * endpoint annoté {@link RequiresPermission}. Le rôle et l'organisation viennent exclusivement
 * du principal authentifié (JWT ou token d'écran) — jamais d'une valeur fournie par le client.
 */
@Aspect
@Component
@RequiredArgsConstructor
public class PermissionAspect {

    private final PermissionService permissionService;

    @Before("@annotation(requiresPermission)")
    public void checkPermission(RequiresPermission requiresPermission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentUser currentUser)) {
            throw new UnauthorizedActionException("Authentification requise");
        }
        if (!permissionService.hasPermission(currentUser.role(), currentUser.organizationId(), requiresPermission.value())) {
            throw new UnauthorizedActionException("Permission manquante : " + requiresPermission.value());
        }
    }
}
