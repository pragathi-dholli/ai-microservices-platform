package com.pragathi.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pragathi.gateway.dto.AiRequest;
import com.pragathi.gateway.dto.AiResponse;
import com.pragathi.gateway.service.AzureOpenAiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("AiController — MockMvc tests")
class AiControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean
    AzureOpenAiService aiService;

    @BeforeEach
    void setUp() {
        when(aiService.generateText(any()))
                .thenReturn(new AiResponse("Mocked generated text", AiRequest.RequestType.GENERATE, true));
        when(aiService.summarise(any()))
                .thenReturn(new AiResponse("Mocked summary output", AiRequest.RequestType.SUMMARISE, true));
        when(aiService.explainBillingRecord(any()))
                .thenReturn(new AiResponse("Invoice INV-2026-01001 is for £150.00 due 1 June 2026.",
                        AiRequest.RequestType.BILLING_EXPLAIN, true));
    }

    // ── Security — unauthenticated ─────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/ai/generate without token returns 401")
    void generate_noToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/ai/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AiRequest("hello", AiRequest.RequestType.GENERATE, null))))
                .andExpect(status().isUnauthorized());
    }

    // ── Generate ───────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/v1/ai/generate with ROLE_USER returns 200 and content")
    void generate_asUser_returns200() throws Exception {
        AiRequest request = new AiRequest("Explain event-driven architecture", AiRequest.RequestType.GENERATE, null);

        mockMvc.perform(post("/api/v1/ai/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Mocked generated text"))
                .andExpect(jsonPath("$.requestType").value("GENERATE"))
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /api/v1/ai/generate with ROLE_ADMIN returns 200")
    void generate_asAdmin_returns200() throws Exception {
        AiRequest request = new AiRequest("Summarise Spring Boot 3 features", AiRequest.RequestType.GENERATE, null);

        mockMvc.perform(post("/api/v1/ai/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/v1/ai/generate with blank content returns 400")
    void generate_blankContent_returns400() throws Exception {
        AiRequest request = new AiRequest("", AiRequest.RequestType.GENERATE, null);

        mockMvc.perform(post("/api/v1/ai/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.content").exists());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/v1/ai/generate with null type returns 400")
    void generate_nullType_returns400() throws Exception {
        String body = """
                { "content": "some text", "type": null }
                """;

        mockMvc.perform(post("/api/v1/ai/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── Summarise ──────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/v1/ai/summarise returns SUMMARISE type response")
    void summarise_asUser_returns200() throws Exception {
        mockMvc.perform(post("/api/v1/ai/summarise")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("A very long document that needs summarising..."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestType").value("SUMMARISE"))
                .andExpect(jsonPath("$.content").value("Mocked summary output"));
    }

    // ── Billing explain ────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("GET /api/v1/ai/billing/{id}/explain returns billing explanation")
    void explainBilling_asUser_returns200() throws Exception {
        mockMvc.perform(get("/api/v1/ai/billing/INV-2026-01001/explain")
                        .param("details", "Consulting - May 2026, £150.00, due 2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestType").value("BILLING_EXPLAIN"))
                .andExpect(jsonPath("$.content").isNotEmpty());
    }
}
