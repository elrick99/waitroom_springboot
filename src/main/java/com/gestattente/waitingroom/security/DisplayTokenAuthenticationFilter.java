package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.display.entity.Display;
import com.gestattente.waitingroom.display.service.DisplayService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authentification des écrans d'affichage par token d'appareil (pas de compte utilisateur).
 * En-tête dédié X-Display-Token, distinct du Bearer JWT utilisé par les comptes humains.
 */
@Component
@RequiredArgsConstructor
public class DisplayTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String DISPLAY_TOKEN_HEADER = "X-Display-Token";

    private final DisplayService displayService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = request.getHeader(DISPLAY_TOKEN_HEADER);
        if (token != null && !token.isBlank()) {
            try {
                Display display = displayService.authenticateByToken(token);
                CurrentUser currentUser = new CurrentUser(display.getId(), display.getOrganizationId(), UserRole.DISPLAY, null);
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_DISPLAY"));
                var authentication = new UsernamePasswordAuthenticationToken(currentUser, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                displayService.recordPing(display.getId());
            } catch (RuntimeException e) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
