package com.pragathi.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Registers a custom HealthIndicator that verifies the Azure OpenAI
 * configuration is present at startup.
 *
 * Kubernetes readiness probe hits /actuator/health/readiness — if this
 * indicator returns DOWN, AKS will not send traffic to the pod.
 *
 * Liveness  → /actuator/health/liveness   (is the JVM alive?)
 * Readiness → /actuator/health/readiness  (ready to serve traffic?)
 *
 * Both probes are enabled by:
 *   management.endpoint.health.probes.enabled: true   (in application.yml)
 */
@Slf4j
@Configuration
public class ActuatorConfig {

    @Bean(name = "azureOpenAi")
    public HealthIndicator azureOpenAiHealthIndicator(
            @Value("${spring.ai.azure.openai.endpoint:}") String endpoint,
            @Value("${spring.ai.azure.openai.api-key:}") String apiKey) {

        return () -> {
            if (!StringUtils.hasText(endpoint)) {
                return Health.down()
                        .withDetail("reason", "AZURE_OPENAI_ENDPOINT is not configured")
                        .build();
            }
            if (!StringUtils.hasText(apiKey)) {
                return Health.down()
                        .withDetail("reason", "AZURE_OPENAI_API_KEY is not configured")
                        .build();
            }
            // Mask the endpoint for safe logging (show only the resource name)
            String maskedEndpoint = endpoint.replaceAll("https://([^.]+).*", "https://$1…");
            return Health.up()
                    .withDetail("endpoint", maskedEndpoint)
                    .withDetail("status", "configuration present")
                    .build();
        };
    }
}
