package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.common.enums.UserRole;
import com.gestattente.waitingroom.counter.entity.Counter;
import com.gestattente.waitingroom.counter.repository.CounterRepository;
import com.gestattente.waitingroom.queue.entity.Queue;
import com.gestattente.waitingroom.queue.repository.QueueRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Authentifie la frame CONNECT via le JWT (header Authorization) et restreint chaque SUBSCRIBE
 * aux topics de l'organisation de l'utilisateur — jamais d'accès cross-tenant sur un topic.
 */
@Component
@RequiredArgsConstructor
public class JwtChannelInterceptor implements ChannelInterceptor {

    private static final String ORGANIZATION_TOPIC_PREFIX = "/topic/organization/";
    private static final String QUEUE_TOPIC_PREFIX = "/topic/queue/";
    private static final String COUNTER_TOPIC_PREFIX = "/topic/counter/";

    private final JwtService jwtService;
    private final QueueRepository queueRepository;
    private final CounterRepository counterRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticate(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            ensureSubscriptionAllowed(accessor);
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException("Authentification requise pour la connexion WebSocket");
        }
        try {
            Claims claims = jwtService.parseAndValidate(header.substring(7));
            CurrentUser currentUser = new CurrentUser(
                    jwtService.extractUserId(claims),
                    jwtService.extractOrganizationId(claims),
                    jwtService.extractRole(claims),
                    claims.get("email", String.class));
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + currentUser.role().name()));
            accessor.setUser(new UsernamePasswordAuthenticationToken(currentUser, null, authorities));
        } catch (JwtException | IllegalArgumentException e) {
            throw new MessagingException("Token JWT invalide");
        }
    }

    private void ensureSubscriptionAllowed(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof UsernamePasswordAuthenticationToken authentication)
                || !(authentication.getPrincipal() instanceof CurrentUser currentUser)) {
            throw new MessagingException("Authentification requise");
        }
        if (currentUser.role() == UserRole.SUPER_ADMIN) {
            return;
        }
        String destination = accessor.getDestination();
        if (destination == null) {
            return;
        }
        UUID organizationId = currentUser.organizationId();

        if (destination.startsWith(ORGANIZATION_TOPIC_PREFIX)) {
            String rest = destination.substring(ORGANIZATION_TOPIC_PREFIX.length());
            UUID topicOrganizationId = UUID.fromString(rest.substring(0, rest.indexOf('/')));
            requireSameOrganization(topicOrganizationId, organizationId);
        } else if (destination.startsWith(QUEUE_TOPIC_PREFIX)) {
            UUID queueId = UUID.fromString(destination.substring(QUEUE_TOPIC_PREFIX.length()));
            Queue queue = queueRepository.findById(queueId).orElseThrow(() -> new MessagingException("File introuvable"));
            requireSameOrganization(queue.getOrganizationId(), organizationId);
        } else if (destination.startsWith(COUNTER_TOPIC_PREFIX)) {
            UUID counterId = UUID.fromString(destination.substring(COUNTER_TOPIC_PREFIX.length()));
            Counter counter = counterRepository.findById(counterId).orElseThrow(() -> new MessagingException("Guichet introuvable"));
            requireSameOrganization(counter.getOrganizationId(), organizationId);
        }
    }

    private void requireSameOrganization(UUID topicOrganizationId, UUID currentOrganizationId) {
        if (!topicOrganizationId.equals(currentOrganizationId)) {
            throw new MessagingException("Accès refusé à ce topic");
        }
    }
}
