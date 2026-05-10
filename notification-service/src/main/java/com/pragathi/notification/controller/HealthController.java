package com.pragathi.notification.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Lightweight health/info endpoint supplementing Spring Actuator.
 *
 * Kubernetes liveness and readiness probes hit /actuator/health/liveness
 * and /actuator/health/readiness respectively (configured in application.yml).
 * This controller adds a human-readable /api/v1/notifications/info endpoint
 * useful for quick operational checks.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class HealthController {

    @Value("${spring.application.name:notification-service}")
    private String serviceName;

    @Value("${spring.kafka.bootstrap-servers:unknown}")
    private String kafkaBootstrapServers;

    @Value("${app.kafka.topics.billing-events:billing.events}")
    private String billingEventsTopic;

    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        return ResponseEntity.ok(Map.of(
                "service",    serviceName,
                "status",     "UP",
                "timestamp",  Instant.now().toString(),
                "kafka", Map.of(
                        "bootstrapServers", kafkaBootstrapServers,
                        "subscribedTopic",  billingEventsTopic
                )
        ));
    }
}
