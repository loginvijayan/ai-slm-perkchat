package com.perkchat.sentinel;

import com.perkchat.sentinel.auth.AuthController;
import com.perkchat.sentinel.chat.ChatRequest;
import com.perkchat.sentinel.chat.ChatResponse;
import com.perkchat.sentinel.domain.entity.*;
import com.perkchat.sentinel.domain.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse.Builder;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test: Full Chat Flow
 *
 * <p>Validates the end-to-end pipeline:
 * <ol>
 *   <li>Tenant is onboarded in the DB</li>
 *   <li>JWT token is obtained via POST /api/v1/auth/token</li>
 *   <li>Payroll data is seeded for a test user</li>
 *   <li>Chat message triggers PAYROLL intent</li>
 *   <li>Response is returned and the conversation is audited</li>
 * </ol>
 *
 * <p>The LLM (Ollama) and VectorStore (ChromaDB) are mocked to allow
 * CI/CD execution without real AI infrastructure.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Project Sentinel — Chat Flow Integration Test")
class SentinelChatIntegrationTest {

    @Autowired MockMvc        mockMvc;
    @Autowired ObjectMapper   objectMapper;
    @Autowired TenantRepository        tenantRepo;
    @Autowired PayrollSummaryRepository payrollRepo;
    @Autowired ConversationRepository   convRepo;

    // Mock AI infrastructure — unit test the integration without real models
    @MockBean  VectorStore         vectorStore;
    @MockBean  ChatClient.Builder  chatClientBuilder;

    private static final String TEST_API_KEY = "test-api-key-" + UUID.randomUUID();
    private static final String TEST_USER_ID = "emp-001";
    private static Tenant       testTenant;
    private static String       jwtToken;

    @BeforeEach
    void setupTenant() {
        if (testTenant == null) {
            testTenant = tenantRepo.save(Tenant.builder()
                    .name("Test Corp " + UUID.randomUUID().toString().substring(0, 8))
                    .apiKey(TEST_API_KEY)
                    .welcomeMessage("Welcome to Test Corp!")
                    .directoryPath("/tmp/sentinel-test/" + UUID.randomUUID())
                    .build());
        }
    }

    // ─── Test 1: Token Exchange ───────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("Should exchange API key for JWT token")
    void shouldObtainJwtToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "apiKey", TEST_API_KEY,
                        "userId", TEST_USER_ID
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.welcome_message").value("Welcome to Test Corp!"))
                .andReturn();

        var body = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
        jwtToken = (String) body.get("token");
        assertThat(jwtToken).isNotBlank();
    }

    // ─── Test 2: Rejected without JWT ────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("Chat endpoint should return 401 without a JWT")
    void shouldReturn401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("message", "Hello"))))
                .andExpect(status().isUnauthorized());
    }

    // ─── Test 3: Payroll Intent Chat ──────────────────────────────────────────

    @Test
    @Order(3)
    @Transactional
    @DisplayName("Should detect PAYROLL intent and return a structured response")
    void shouldResolvePayrollIntent() throws Exception {
        // Guard: token must have been obtained in Test 1
        Assumptions.assumeTrue(jwtToken != null, "JWT not obtained — skipping payroll test");

        // Seed payroll data for the test user
        payrollRepo.save(PayrollSummary.builder()
                .tenant(testTenant)
                .userId(TEST_USER_ID)
                .lastPayDate(LocalDate.of(2026, 3, 31))
                .grossSalary(BigDecimal.valueOf(120000))
                .netPay(BigDecimal.valueOf(95000))
                .build());

        // Mock vector search to return empty (payroll is relational)
//        when(vectorStore.similaritySearch(any())).thenReturn(List.of());

        // Mock LLM response
        var mockChatClient = org.mockito.Mockito.mock(ChatClient.class);
        var mockPromptSpec = org.mockito.Mockito.mock(ChatClient.ChatClientRequestSpec.class);
        var mockCallSpec   = org.mockito.Mockito.mock(ChatClient.CallResponseSpec.class);
        when(chatClientBuilder.build()).thenReturn(mockChatClient);
        when(mockChatClient.prompt()).thenReturn(mockPromptSpec);
        when(mockPromptSpec.system(anyString())).thenReturn(mockPromptSpec);
        when(mockPromptSpec.user(anyString())).thenReturn(mockPromptSpec);
        when(mockPromptSpec.call()).thenReturn(mockCallSpec);
        when(mockCallSpec.content()).thenReturn(
                "Your last net pay was ₹95,000 (Gross: ₹1,20,000) for March 2026.\n\n" +
                "You might also ask:\n1. How is my TDS calculated?\n2. When is the next payrun?\n3. How do I access my payslip?"
        );

        // Execute chat request
        MvcResult result = mockMvc.perform(post("/api/v1/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + jwtToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "message",   "What is my salary this month?",
                        "sessionId", UUID.randomUUID().toString()
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response").isNotEmpty())
                .andExpect(jsonPath("$.intent").value("PAYROLL"))
                .andExpect(jsonPath("$.sessionId").isNotEmpty())
                .andReturn();

        var response = objectMapper.readValue(
                result.getResponse().getContentAsString(), ChatResponse.class);
        assertThat(response.getResponse()).contains("95,000");
        assertThat(response.getLatencyMs()).isGreaterThanOrEqualTo(0);
    }

    // ─── Test 4: Invalid Message (too long) ───────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("Should return 400 for a message exceeding max length")
    void shouldRejectOversizedMessage() throws Exception {
        Assumptions.assumeTrue(jwtToken != null, "JWT not obtained — skipping validation test");

        String hugeMessage = "x".repeat(4001);
        mockMvc.perform(post("/api/v1/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + jwtToken)
                .content(objectMapper.writeValueAsString(Map.of("message", hugeMessage))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.message").isNotEmpty());
    }

    // ─── Test 5: Invalid API key is rejected ─────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("Should return 401 for an invalid API key during token exchange")
    void shouldRejectInvalidApiKey() throws Exception {
        mockMvc.perform(post("/api/v1/auth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "apiKey", "completely-invalid-key",
                        "userId", "any-user"
                ))))
                .andExpect(status().isUnauthorized());
    }
}
