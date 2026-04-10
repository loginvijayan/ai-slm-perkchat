package com.perkchat.sentinel.auth;

import com.perkchat.sentinel.domain.entity.Tenant;
import com.perkchat.sentinel.domain.repository.TenantRepository;
import com.perkchat.sentinel.security.JwtTokenProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Provides the JWT token exchange endpoint.
 * Clients present their tenant API key (issued during onboarding) to obtain a JWT.
 * The JWT is then used on all subsequent Chat API calls.
 */
@RestController
@RequestMapping(value = "/api/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "Token exchange using tenant API key")
public class AuthController {

    private final TenantRepository tenantRepository;
    private final JwtTokenProvider jwtTokenProvider;

    /**
     * POST /api/v1/auth/token
     * Exchange a tenant API key for a signed JWT.
     */
    @PostMapping("/token")
    @Operation(summary = "Exchange API key for JWT",
               description = "Provide a valid tenant api_key and userId. Returns a signed JWT for chat API calls.")
    public ResponseEntity<?> token(@Valid @RequestBody TokenRequest request) {

        Tenant tenant = tenantRepository.findByApiKey(request.getApiKey())
                .orElse(null);

        if (tenant == null) {
            log.warn("[AUTH] Invalid API key presented from potential user='{}'", request.getUserId());
            // Return 401 without revealing whether the key exists (OWASP)
            return ResponseEntity.status(401).body(Map.of("error", "Invalid credentials."));
        }

        String sessionId = UUID.randomUUID().toString();
        String token     = jwtTokenProvider.generateToken(tenant.getId(), request.getUserId(), sessionId);

        log.info("[AUTH] Token issued for tenant='{}' user='{}'", tenant.getName(), request.getUserId());

        return ResponseEntity.ok(Map.of(
                "token",          token,
                "session_id",     sessionId,
                "tenant_name",    tenant.getName(),
                "welcome_message", tenant.getWelcomeMessage()
        ));
    }

    @Data
    static class TokenRequest {
        @NotBlank private String apiKey;
        @NotBlank private String userId;
    }
}
