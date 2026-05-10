package com.pragathi.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pragathi.notification.consumer.BillingEventConsumer;
import com.pragathi.notification.service.EmailNotificationService;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(
        partitions = 1,
        topics = {"billing.events"},
        brokerProperties = {"listeners=PLAINTEXT://localhost:9093", "port=9093"}
)
@DirtiesContext
@DisplayName("BillingEventConsumer — EmbeddedKafka integration tests")
class BillingEventConsumerTest {

    @Autowired EmbeddedKafkaBroker embeddedKafkaBroker;
    @MockBean  EmailNotificationService emailService;

    private KafkaTemplate<String, Object> testProducer;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Map<String, Object> producerProps = new HashMap<>(
                KafkaTestUtils.producerProps(embeddedKafkaBroker));
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);

        testProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProps));
    }

    @Test
    @DisplayName("InvoiceCreated event triggers sendInvoiceCreatedNotification")
    void invoiceCreated_triggersEmailNotification() throws Exception {
        String customerId = UUID.randomUUID().toString();
        Map<String, Object> event = Map.of(
                "@type",         "InvoiceCreated",
                "eventId",       UUID.randomUUID().toString(),
                "customerId",    customerId,
                "invoiceNumber", "INV-2026-09001",
                "amount",        "149.99",
                "currency",      "GBP"
        );

        testProducer.send(new ProducerRecord<>("billing.events", customerId, event));

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                verify(emailService, times(1))
                        .sendInvoiceCreatedNotification(
                                eq(customerId), eq("INV-2026-09001"),
                                eq("149.99"),   eq("GBP")));
    }

    @Test
    @DisplayName("InvoicePaid event triggers sendPaymentConfirmation")
    void invoicePaid_triggersPaymentConfirmation() {
        String customerId = UUID.randomUUID().toString();
        Map<String, Object> event = Map.of(
                "@type",         "InvoicePaid",
                "eventId",       UUID.randomUUID().toString(),
                "customerId",    customerId,
                "invoiceNumber", "INV-2026-09002",
                "amount",        "500.00"
        );

        testProducer.send(new ProducerRecord<>("billing.events", customerId, event));

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                verify(emailService, times(1))
                        .sendPaymentConfirmation(
                                eq(customerId), eq("INV-2026-09002"), eq("500.00")));
    }

    @Test
    @DisplayName("InvoiceOverdue event triggers sendOverdueNotification")
    void invoiceOverdue_triggersOverdueNotification() {
        String customerId = UUID.randomUUID().toString();
        Map<String, Object> event = Map.of(
                "@type",         "InvoiceOverdue",
                "eventId",       UUID.randomUUID().toString(),
                "customerId",    customerId,
                "invoiceNumber", "INV-2026-09003",
                "amount",        "75.00",
                "daysOverdue",   7
        );

        testProducer.send(new ProducerRecord<>("billing.events", customerId, event));

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() ->
                verify(emailService, times(1))
                        .sendOverdueNotification(eq(customerId), eq("INV-2026-09003"), eq(7L)));
    }

    @Test
    @DisplayName("Unknown event type is silently ignored — no email sent")
    void unknownEventType_isIgnored() throws InterruptedException {
        String customerId = UUID.randomUUID().toString();
        Map<String, Object> event = Map.of(
                "@type",      "UnknownEvent",
                "customerId", customerId
        );

        testProducer.send(new ProducerRecord<>("billing.events", customerId, event));

        TimeUnit.SECONDS.sleep(3);
        verifyNoInteractions(emailService);
    }
}
