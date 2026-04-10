package com.perkchat.sentinel.chat;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Module C — Chat REST Controller
 *
 * <p>Exposes the primary chat endpoint. Requires a valid JWT
 * (issued from POST /api/v1/auth/token using the tenant API key).
 */
@RestController
@RequestMapping(value = "/api/v1/chat", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Hybrid RAG chat endpoint")
@SecurityRequirement(name = "bearerAuth")
public class ChatController {

    private final ChatService chatService;

    /**
     * POST /api/v1/chat
     * Accept a user message and return an LLM-generated response with follow-up questions.
     *
     * @param request  Validated chat request body
     * @return 200 OK with {@link ChatResponse}
     */
    @PostMapping
    @Operation(summary = "Send a message", description =
            "Processes a user message through the hybrid RAG pipeline (vector + relational) " +
            "and returns an AI-generated response with follow-up suggestions.")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        ChatResponse response = chatService.processMessage(request);
        return ResponseEntity.ok(response);
    }
}
