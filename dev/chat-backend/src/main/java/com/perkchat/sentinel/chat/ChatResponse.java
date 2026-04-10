package com.perkchat.sentinel.chat;

import lombok.Builder;
import lombok.Data;

/**
 * Outbound response from POST /api/v1/chat.
 */
@Data
@Builder
public class ChatResponse {
    private String sessionId;
    private String response;
    private String intent;
    private long   latencyMs;
}
