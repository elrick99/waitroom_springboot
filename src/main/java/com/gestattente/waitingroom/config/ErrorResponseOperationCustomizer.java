package com.gestattente.waitingroom.config;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.method.HandlerMethod;

/**
 * Documente automatiquement, sur chaque endpoint, les réponses d'erreur standard produites par
 * le {@code GlobalExceptionHandler} — sans dupliquer les mêmes {@code @ApiResponse} sur chacune
 * des dizaines de méthodes de contrôleur. La présence de chaque code (400/401/403/404/409) est
 * déduite de la forme réelle de l'endpoint (corps/paramètres, sécurité, variable de chemin, verbe
 * HTTP) plutôt que déclarée manuellement à chaque fois.
 */
@Component
public class ErrorResponseOperationCustomizer implements OperationCustomizer {

    private static final String ERROR_SCHEMA_REF = "#/components/schemas/ErrorResponse";

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ApiResponses responses = operation.getResponses();
        boolean isPublic = operation.getSecurity() != null
                && (operation.getSecurity().isEmpty() || operation.getSecurity().stream().anyMatch(SecurityRequirement::isEmpty));
        boolean hasBody = operation.getRequestBody() != null;
        boolean hasPathParam = operation.getParameters() != null
                && operation.getParameters().stream().anyMatch(p -> "path".equals(p.getIn()));
        boolean hasQueryParam = operation.getParameters() != null
                && operation.getParameters().stream().anyMatch(p -> "query".equals(p.getIn()));
        boolean isMutating = hasAnnotation(handlerMethod, PostMapping.class)
                || hasAnnotation(handlerMethod, PutMapping.class)
                || hasAnnotation(handlerMethod, PatchMapping.class)
                || hasAnnotation(handlerMethod, DeleteMapping.class);

        if (hasBody || hasQueryParam) {
            addIfAbsent(responses, "400", "Requête invalide (validation, paramètre manquant ou malformé)");
        }
        if (!isPublic) {
            addIfAbsent(responses, "401", "Authentification requise (token JWT ou token d'écran absent/invalide/expiré)");
            addIfAbsent(responses, "403", "Le rôle de l'utilisateur ne dispose pas de la permission requise");
        }
        if (hasPathParam) {
            addIfAbsent(responses, "404", "Ressource introuvable (y compris si elle existe dans une autre organisation)");
        }
        if (isMutating) {
            addIfAbsent(responses, "409", "Conflit métier (doublon, transition d'état invalide, ressource encore référencée...)");
        }
        addIfAbsent(responses, "500", "Erreur interne inattendue");

        return operation;
    }

    private boolean hasAnnotation(HandlerMethod handlerMethod, Class<? extends java.lang.annotation.Annotation> type) {
        return handlerMethod.getMethod().isAnnotationPresent(type);
    }

    private void addIfAbsent(ApiResponses responses, String code, String description) {
        if (responses.containsKey(code)) {
            return;
        }
        responses.addApiResponse(code, new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/json", new MediaType().schema(new Schema<>().$ref(ERROR_SCHEMA_REF)))));
    }
}
