package com.gestattente.waitingroom.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le schéma "bearerAuth" est appliqué par défaut à tous les endpoints ; les endpoints publics
 * (register-organization, login, refresh, forgot/reset-password) le neutralisent explicitement
 * via @SecurityRequirements() sur leur méthode.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI waitingRoomOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Salle d'attente API")
                        .description(
                                "API de gestion de salle d'attente et de files d'attente pour établissements "
                                        + "multi-services (banques, cliniques, administrations...) — SaaS multi-tenant.")
                        .version("v1")
                        .contact(new Contact().name("Équipe Salle d'attente")))
                .components(new Components()
                        .addSchemas("ErrorResponse", errorResponseSchema())
                        .addSecuritySchemes(
                                "bearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Token JWT obtenu via /api/v1/auth/login ou /api/v1/auth/register-organization"))
                        .addSecuritySchemes(
                                "displayToken",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .name("X-Display-Token")
                                        .description("Token d'appareil d'un écran d'affichage, obtenu à la création via POST /api/v1/displays")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    /** Reflète {@code common.response.ErrorResponse}, produit par le {@code GlobalExceptionHandler}. */
    private Schema<?> errorResponseSchema() {
        return new Schema<>()
                .type("object")
                .addProperty("success", new Schema<>().type("boolean").example(false))
                .addProperty("message", new StringSchema().example("Description lisible de l'erreur"))
                .addProperty("errorCode", new StringSchema().example("RESOURCE_NOT_FOUND"))
                .addProperty("timestamp", new StringSchema().format("date-time"));
    }
}
