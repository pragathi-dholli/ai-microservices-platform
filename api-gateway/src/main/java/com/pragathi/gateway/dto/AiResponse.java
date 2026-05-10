package com.pragathi.gateway.dto;

public record AiResponse(
        String content,
        AiRequest.RequestType requestType,
        boolean success
) {}
