package com.perkchat.sentinel.security;

import java.util.UUID;

/**
 * Thread-local holder for the active tenant context derived from the JWT.
 * Populated by {@link JwtAuthenticationFilter} and cleared in the finally block.
 * Services consume this to scope all DB and vector queries to the active tenant.
 */
public final class TenantContextHolder {

    private static final ThreadLocal<TenantContext> CONTEXT = new ThreadLocal<>();

    private TenantContextHolder() {}

    public static void set(UUID tenantId, String userId, String sessionId) {
        CONTEXT.set(new TenantContext(tenantId, userId, sessionId));
    }

    public static TenantContext get() {
        TenantContext ctx = CONTEXT.get();
        if (ctx == null) {
            throw new IllegalStateException("No tenant context present. Ensure a valid JWT is provided.");
        }
        return ctx;
    }

    public static void clear() {
        CONTEXT.remove();
    }

    public record TenantContext(UUID tenantId, String userId, String sessionId) {}
}
