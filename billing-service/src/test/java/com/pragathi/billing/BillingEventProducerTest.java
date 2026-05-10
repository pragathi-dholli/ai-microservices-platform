package com.pragathi.billing;

import com.pragathi.billing.domain.Invoice;
import com.pragathi.billing.event.BillingEvent;
import com.pragathi.billing.event.BillingEventProducer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BillingEventProducer — unit tests")
class BillingEventProducerTest {

    @Mock
    KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    BillingEventProducer producer;

    @Captor
    ArgumentCaptor<String> topicCaptor;

    @Captor
    ArgumentCaptor<String> keyCaptor;

    @Captor
    ArgumentCaptor<Object> valueCaptor;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(producer, "billingEventsTopic", "billing.events");

        // Default: simulate successful send
        CompletableFuture<SendResult<String, Object>> future = new CompletableFuture<>();
        future.complete(mock(SendResult.class));
        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(future);
    }

    @Test
    @DisplayName("publish(InvoiceCreated) sends to billing.events with customerId as key")
    void publish_invoiceCreated_sendsCorrectTopicAndKey() {
        Invoice invoice = buildInvoice(Invoice.InvoiceStatus.PENDING);
        BillingEvent event = BillingEvent.invoiceCreated(invoice);

        producer.publish(event);

        verify(kafkaTemplate).send(topicCaptor.capture(), keyCaptor.capture(), valueCaptor.capture());

        assertThat(topicCaptor.getValue()).isEqualTo("billing.events");
        assertThat(keyCaptor.getValue()).isEqualTo(invoice.getCustomerId().toString());
        assertThat(valueCaptor.getValue()).isInstanceOf(BillingEvent.InvoiceCreated.class);
    }

    @Test
    @DisplayName("publish(InvoicePaid) sends InvoicePaid event with correct customerId key")
    void publish_invoicePaid_sendsCorrectEvent() {
        Invoice invoice = buildInvoice(Invoice.InvoiceStatus.PAID);
        BillingEvent event = BillingEvent.invoicePaid(invoice);

        producer.publish(event);

        verify(kafkaTemplate).send(anyString(), keyCaptor.capture(), valueCaptor.capture());
        assertThat(keyCaptor.getValue()).isEqualTo(invoice.getCustomerId().toString());
        assertThat(valueCaptor.getValue()).isInstanceOf(BillingEvent.InvoicePaid.class);
    }

    @Test
    @DisplayName("publish does not throw when Kafka send fails (fail-silent, logs error)")
    void publish_kafkaFails_doesNotThrow() {
        CompletableFuture<SendResult<String, Object>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka broker unavailable"));
        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(failedFuture);

        Invoice invoice = buildInvoice(Invoice.InvoiceStatus.PENDING);
        BillingEvent event = BillingEvent.invoiceCreated(invoice);

        // Must not propagate the exception to the caller
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> producer.publish(event));
    }

    // ── helper ────────────────────────────────────────────────────────────

    private Invoice buildInvoice(Invoice.InvoiceStatus status) {
        Invoice inv = new Invoice();
        inv.setId(UUID.randomUUID());
        inv.setCustomerId(UUID.randomUUID());
        inv.setInvoiceNumber("INV-2026-99999");
        inv.setAmount(new BigDecimal("250.00"));
        inv.setCurrency("GBP");
        inv.setStatus(status);
        inv.setDueDate(LocalDate.now().plusDays(30));
        return inv;
    }
}
