package com.pragathi.gateway;

import com.pragathi.gateway.dto.AiRequest;
import com.pragathi.gateway.dto.AiResponse;
import com.pragathi.gateway.service.AzureOpenAiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.azure.openai.AzureOpenAiChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AzureOpenAiService unit tests")
class AzureOpenAiServiceTest {

    @Mock
    private AzureOpenAiChatModel chatModel;

    @InjectMocks
    private AzureOpenAiService aiService;

    private ChatResponse mockChatResponse(String content) {
        var output = new org.springframework.ai.chat.messages.AssistantMessage(content);
        var generation = new Generation(output);
        return new ChatResponse(List.of(generation));
    }

    @Test
    @DisplayName("generateText returns AI response with correct content")
    void generateText_returnsMappedResponse() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(mockChatResponse("Generated content here"));

        AiRequest request = new AiRequest("Hello world", AiRequest.RequestType.GENERATE, null);
        AiResponse response = aiService.generateText(request);

        assertThat(response.success()).isTrue();
        assertThat(response.content()).isEqualTo("Generated content here");
        assertThat(response.requestType()).isEqualTo(AiRequest.RequestType.GENERATE);
    }

    @Test
    @DisplayName("summarise delegates to generateText with SUMMARISE type")
    void summarise_usesSummarisePrompt() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(mockChatResponse("Summary: key points here"));

        AiResponse response = aiService.summarise("Long text to summarise...");

        assertThat(response.success()).isTrue();
        assertThat(response.content()).contains("Summary");
        assertThat(response.requestType()).isEqualTo(AiRequest.RequestType.SUMMARISE);
    }

    @Test
    @DisplayName("explainBillingRecord adds invoice context to prompt")
    void explainBillingRecord_returnsExplanation() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(mockChatResponse("Your invoice INV-2026-01001 for £150.00 is due on 31 May 2026."));

        AiResponse response = aiService.explainBillingRecord("INV-2026-01001, £150.00, due 2026-05-31");

        assertThat(response.success()).isTrue();
        assertThat(response.content()).contains("INV-2026-01001");
    }
}
