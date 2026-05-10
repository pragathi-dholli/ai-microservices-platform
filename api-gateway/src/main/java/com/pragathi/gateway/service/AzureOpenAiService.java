package com.pragathi.gateway.service;

import com.pragathi.gateway.dto.AiRequest;
import com.pragathi.gateway.dto.AiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.azure.openai.AzureOpenAiChatModel;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AzureOpenAiService {

    private final AzureOpenAiChatModel chatModel;

    private static final String SUMMARISE_SYSTEM_PROMPT = """
            You are a precise, professional summarisation assistant.
            Produce concise summaries that retain all key information.
            Use bullet points for multi-point content.
            Keep the language clear and neutral.
            """;

    private static final String GENERATE_SYSTEM_PROMPT = """
            You are a helpful AI assistant integrated into a microservices billing platform.
            Provide accurate, contextual, and professional responses.
            Do not invent facts or fabricate data.
            """;

    /**
     * Generates a text response using Azure OpenAI GPT-4 with prompt engineering optimisation.
     */
    public AiResponse generateText(AiRequest request) {
        log.info("Generating text for request type: {}", request.type());

        String systemPrompt = switch (request.type()) {
            case SUMMARISE -> SUMMARISE_SYSTEM_PROMPT;
            default -> GENERATE_SYSTEM_PROMPT;
        };

        Prompt prompt = new Prompt(List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(request.content())
        ));

        String responseContent = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getContent();

        log.debug("AI response generated successfully, length={}", responseContent.length());

        return new AiResponse(responseContent, request.type(), true);
    }

    /**
     * Summarises text content using Azure OpenAI.
     */
    public AiResponse summarise(String text) {
        return generateText(new AiRequest(text, AiRequest.RequestType.SUMMARISE, null));
    }

    /**
     * Generates a billing explanation for a given invoice.
     */
    public AiResponse explainBillingRecord(String invoiceDetails) {
        String augmentedContent = """
                Explain the following billing record in plain English for a customer.
                Be concise, friendly, and highlight any important dates or totals.
                
                Invoice details:
                %s
                """.formatted(invoiceDetails);

        return generateText(new AiRequest(augmentedContent, AiRequest.RequestType.BILLING_EXPLAIN, null));
    }
}
