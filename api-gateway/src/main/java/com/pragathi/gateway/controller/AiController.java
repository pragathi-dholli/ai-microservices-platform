package com.pragathi.gateway.controller;

import com.pragathi.gateway.dto.AiRequest;
import com.pragathi.gateway.dto.AiResponse;
import com.pragathi.gateway.service.AzureOpenAiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiController {

    private final AzureOpenAiService aiService;

    /**
     * Generate text using Azure OpenAI GPT-4.
     * Requires authenticated user with ROLE_USER or ROLE_ADMIN.
     */
    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<AiResponse> generate(@Valid @RequestBody AiRequest request) {
        log.info("AI generate request, type={}", request.type());
        AiResponse response = aiService.generateText(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Summarise a piece of text via Azure OpenAI.
     */
    @PostMapping("/summarise")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<AiResponse> summarise(@RequestBody String text) {
        log.info("Summarise request, length={}", text.length());
        AiResponse response = aiService.summarise(text);
        return ResponseEntity.ok(response);
    }

    /**
     * AI-powered billing record explanation for a customer.
     */
    @GetMapping("/billing/{invoiceId}/explain")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<AiResponse> explainBilling(
            @PathVariable String invoiceId,
            @RequestParam String details) {
        log.info("Billing explain request, invoiceId={}", invoiceId);
        AiResponse response = aiService.explainBillingRecord(details);
        return ResponseEntity.ok(response);
    }
}
