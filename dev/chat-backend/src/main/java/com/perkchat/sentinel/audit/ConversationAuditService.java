package com.perkchat.sentinel.audit;

import com.perkchat.sentinel.domain.entity.Conversation;
import com.perkchat.sentinel.domain.entity.Tenant;
import com.perkchat.sentinel.domain.repository.ConversationRepository;
import com.perkchat.sentinel.domain.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * Module D — Conversation Audit Service
 *
 * <p>Records every chat turn into {@code chatbot.conversations} with a tamper-evident
 * HMAC-SHA256 audit hash chain. Each record includes the hash of the previous turn,
 * creating a cryptographically linked sequence.
 *
 * <p>Hash input = previousHash + "|" + tenantId + "|" + sessionId + "|" + userId
 *                + "|" + message + "|" + response
 *
 * <p>Audit recording is performed asynchronously to avoid adding latency to the chat response.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationAuditService {

    private final ConversationRepository conversationRepository;
    private final TenantRepository       tenantRepository;

    @Value("${sentinel.audit.hmac-secret}")
    private String hmacSecret;

    private static final String HMAC_ALGO = "HmacSHA256";

    /**
     * Asynchronously persists a conversation turn with a chained audit hash.
     * Runs in the Spring async thread pool to avoid blocking the HTTP response.
     */
    @Async
    @Transactional
    public void record(UUID tenantId, String sessionId, String userId,
                       String message, String response, Map<String, Object> metadata) {
        try {
            Tenant tenant = tenantRepository.getReferenceById(tenantId);

            // Retrieve the hash of the previous turn to chain to
            String previousHash = conversationRepository
                    .findLatestByTenantAndSession(tenantId, sessionId)
                    .map(Conversation::getAuditHash)
                    .orElse("GENESIS"); // First message in a new session

            // Compute HMAC: chain previousHash into this turn's hash
            String auditHash = computeHmac(
                    previousHash + "|" + tenantId + "|" + sessionId
                    + "|" + userId + "|" + message + "|" + response
            );

            Conversation conv = Conversation.builder()
                    .tenant(tenant)
                    .sessionId(sessionId)
                    .userId(userId)
                    .message(message)
                    .response(response)
                    .metadata(metadata)
                    .auditHash(auditHash)
                    .build();

            conversationRepository.save(conv);
            log.info("AUDIT session={} user={} intent={} hash={}…",
                    sessionId, userId,
                    metadata.getOrDefault("intent", "N/A"),
                    auditHash.substring(0, 12));

        } catch (Exception e) {
            // Never let audit failure affect the user experience — log and continue
            log.error("[AUDIT] Failed to record conversation turn. session={} error={}",
                    sessionId, e.getMessage(), e);
        }
    }

    /**
     * Computes a HMAC-SHA256 hex digest of the given input.
     */
    private String computeHmac(String input) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            byte[] digest = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }
}
