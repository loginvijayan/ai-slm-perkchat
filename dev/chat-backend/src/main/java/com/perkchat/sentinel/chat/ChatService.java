package com.perkchat.sentinel.chat;

import com.perkchat.sentinel.audit.ConversationAuditService;
import com.perkchat.sentinel.domain.entity.Tenant;
import com.perkchat.sentinel.domain.repository.TenantRepository;
import com.perkchat.sentinel.security.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Module C — Hybrid Chat Service
 *
 * <p>Orchestrates the two-stage retrieval pipeline:
 * <ol>
 *   <li>Intent-based relational lookup (PostgreSQL via JPA)</li>
 *   <li>Semantic vector search (ChromaDB, filtered by tenant_id)</li>
 * </ol>
 *
 * <p>Constructs a rich hybrid system prompt and calls Ollama (Llama 3.2).
 * Every turn is audited via {@link ConversationAuditService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final ChatClient.Builder   chatClientBuilder;
    private final VectorStore          vectorStore;
    private final IntentMatcherService intentMatcher;
    private final ConversationAuditService auditService;
    private final TenantRepository     tenantRepository;

    @Value("${sentinel.chat.bot-name}")
    private String botName;

    @Value("${sentinel.chat.max-vector-results}")
    private int maxVectorResults;

    @Value("${sentinel.chat.follow-up-questions}")
    private int followUpCount;

    /**
     * Processes a user chat message and returns a structured {@link ChatResponse}.
     *
     * @param request  The inbound chat request
     * @return ChatResponse with the LLM answer, intent detected, and session ID
     */
    public ChatResponse processMessage(ChatRequest request) {

        var ctx      = TenantContextHolder.get();
        UUID tenantId  = ctx.tenantId();
        String userId  = ctx.userId();
        String sessionId = request.getSessionId() != null ? request.getSessionId() : ctx.sessionId();

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found: " + tenantId));

        String message = request.getMessage().trim();
        long startMs   = System.currentTimeMillis();

        // ── Stage 1: Intent Detection & Relational Lookup ─────────────────────
        IntentResult intentResult = intentMatcher.detect(message, tenantId, userId);

        // ── Stage 2: Vector Search (ChromaDB, tenant-scoped) ──────────────────
        String vectorContext = performVectorSearch(message, tenantId);

        // ── Stage 3: Build Hybrid Prompt ──────────────────────────────────────
        String systemPrompt = buildSystemPrompt(tenant, intentResult, vectorContext);

        // ── Stage 4: LLM Inference (Ollama / Llama 3.2) ──────────────────────
        log.info("[CHAT] Calling LLM — tenant={} intent={}", tenantId, intentResult.getIntent());

        String llmResponse = chatClientBuilder.build()
                .prompt()
                .system(systemPrompt)
                .user(message)
                .call()
                .content();

        long latencyMs = System.currentTimeMillis() - startMs;

        // ── Stage 5: Audit ────────────────────────────────────────────────────
        Map<String, Object> metadata = Map.of(
                "intent",     intentResult.getIntent().name(),
                "latency_ms", latencyMs,
                "model",      "llama3.2"
        );
        auditService.record(tenantId, sessionId, userId, message, llmResponse, metadata);

        log.info("[CHAT] Responded in {}ms — tenant={} intent={}", latencyMs, tenantId, intentResult.getIntent());

        return ChatResponse.builder()
                .sessionId(sessionId)
                .response(llmResponse)
                .intent(intentResult.getIntent().name())
                .latencyMs(latencyMs)
                .build();
    }

    // ── Private Helpers ───────────────────────────────────────────────────────

    private String performVectorSearch(String message, UUID tenantId) {
        try {
            // 1. Build Filter
            var filterExpr = new FilterExpressionBuilder()
                    .eq("tenant_id", tenantId.toString())
                    .build();

            // 2. Build SearchRequest using the modern builder pattern
            SearchRequest searchReq = SearchRequest.builder()
                    .query(message)
                    .topK(maxVectorResults)
                    .filterExpression(filterExpr)
                    .build();

            // 3. Execute Search
            List<Document> docs = vectorStore.similaritySearch(searchReq);

            if (docs.isEmpty()) {
                log.debug("[CHAT] No vector results found for tenant={}", tenantId);
                return "No relevant documents found in the knowledge base.";
            }

            return docs.stream()
                    .map(Document::getText)
                    .collect(Collectors.joining("\n\n---\n\n"));

        } catch (Exception e) {
            log.warn("[CHAT] Vector search failed: {}", e.getMessage());
            return "Knowledge base unavailable.";
        }
    }

    

    private String buildSystemPrompt(Tenant tenant, IntentResult intentResult, String vectorContext) {
        var sb = new StringBuilder();

        sb.append("You are ").append(botName)
          .append(", the official AI HR assistant for ").append(tenant.getName()).append(".\n\n");

        sb.append("## Context from Knowledge Base\n")
          .append(vectorContext).append("\n\n");

        if (intentResult.hasRelationalData()) {
            sb.append("## Live Employee Data (Use this for precise answers)\n")
              .append("Intent Category: ").append(intentResult.getIntent().name()).append("\n")
              .append(formatRelationalData(intentResult.getRelationalData()))
              .append("\n\n");
        }

        sb.append("## Instructions\n")
          .append("1. Answer the user's question accurately using the context and data above.\n")
          .append("2. If the provided data is insufficient, say so clearly — do not speculate.\n")
          .append("3. Always refer to yourself as ").append(botName).append(".\n")
          .append("4. End your response with exactly ").append(followUpCount)
          .append(" relevant follow-up questions the user might want to ask, prefixed with 'You might also ask:'.\n")
          .append("5. Keep your tone professional, concise, and empathetic.\n");

        return sb.toString();
    }

    private String formatRelationalData(Map<String, Object> data) {
        return data.entrySet().stream()
                .map(e -> "- " + e.getKey().replace("_", " ") + ": " + e.getValue())
                .collect(Collectors.joining("\n"));
    }
}
