package com.pragathi.notification.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.pragathi.notification.service.EmailNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingEventConsumer {

    private final EmailNotificationService emailService;

    @KafkaListener(
            topics = "${app.kafka.topics.billing-events:billing.events}",
            groupId = "${spring.kafka.consumer.group-id:notification-service}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(
            @Payload JsonNode event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        log.info("Received event from topic={}, partition={}, offset={}", topic, partition, offset);

        try {
            String eventType = event.path("@type").asText("");

            switch (eventType) {
                case "InvoiceCreated" -> handleInvoiceCreated(event);
                case "InvoicePaid"    -> handleInvoicePaid(event);
                case "InvoiceOverdue" -> handleInvoiceOverdue(event);
                default -> log.warn("Unknown event type: {}", eventType);
            }
        } catch (Exception e) {
            log.error("Error processing billing event at offset={}: {}", offset, e.getMessage(), e);
            // In production: send to a dead-letter topic (DLT)
        }
    }

    private void handleInvoiceCreated(JsonNode event) {
        String customerId     = event.path("customerId").asText();
        String invoiceNumber  = event.path("invoiceNumber").asText();
        String amount         = event.path("amount").asText();
        String currency       = event.path("currency").asText();

        log.info("Processing InvoiceCreated for customer={}, invoice={}", customerId, invoiceNumber);
        emailService.sendInvoiceCreatedNotification(customerId, invoiceNumber, amount, currency);
    }

    private void handleInvoicePaid(JsonNode event) {
        String customerId    = event.path("customerId").asText();
        String invoiceNumber = event.path("invoiceNumber").asText();
        String amount        = event.path("amount").asText();

        log.info("Processing InvoicePaid for customer={}, invoice={}", customerId, invoiceNumber);
        emailService.sendPaymentConfirmation(customerId, invoiceNumber, amount);
    }

    private void handleInvoiceOverdue(JsonNode event) {
        String customerId    = event.path("customerId").asText();
        String invoiceNumber = event.path("invoiceNumber").asText();
        long daysOverdue     = event.path("daysOverdue").asLong();

        log.info("Processing InvoiceOverdue for customer={}, invoice={}, days={}", customerId, invoiceNumber, daysOverdue);
        emailService.sendOverdueNotification(customerId, invoiceNumber, daysOverdue);
    }
}
