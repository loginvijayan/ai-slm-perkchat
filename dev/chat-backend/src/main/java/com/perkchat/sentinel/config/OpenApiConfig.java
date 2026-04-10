package com.perkchat.sentinel.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * SpringDoc OpenAPI global configuration.
 *
 * <p>Defines the "bearerAuth" JWT security scheme referenced by
 * {@link com.perkchat.sentinel.chat.ChatController} and the
 * Auth controller via {@code @SecurityRequirement(name = "bearerAuth")}.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title       = "PerkChat Sentinel API",
                version     = "1.0.0",
                description = "Hybrid RAG-powered HR chatbot engine. Authenticate via " +
                              "POST /api/v1/auth/token to obtain a JWT, then include it " +
                              "as a Bearer token in subsequent requests.",
                contact     = @Contact(name  = "Sentinel Engineering"),
                license     = @License(name  = "Proprietary")
        ),
        servers = {
                @Server(url = "http://localhost:8080", description = "Local Development"),
        }
)
@SecurityScheme(
        name        = "bearerAuth",           // ← must match @SecurityRequirement(name=...)
        type        = SecuritySchemeType.HTTP,
        scheme      = "bearer",
        bearerFormat = "JWT",
        description = "Obtain a JWT from POST /api/v1/auth/token and paste it here."
)
public class OpenApiConfig {
    // No beans needed — annotations do the work
}
