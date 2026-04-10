package com.perkchat.sentinel.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Inbound request body for POST /api/v1/chat.
 */
@Data
public class ChatRequest {

    @NotBlank(message = "message must not be blank")
    @Size(max = 4000, message = "message must be 4000 characters or fewer")
    private String message;

    /**
     * Optional: Client-supplied session ID to group conversation turns.
     * If omitted, the session ID from the JWT is used.
     */
    @Size(max = 255, message = "sessionId must be 255 characters or fewer")
    private String sessionId;
}
