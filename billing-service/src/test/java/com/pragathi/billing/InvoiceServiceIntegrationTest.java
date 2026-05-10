package com.pragathi.billing;

import com.pragathi.billing.domain.Invoice;
import com.pragathi.billing.dto.CreateInvoiceRequest;
import com.pragathi.billing.dto.InvoiceDto;
import com.pragathi.billing.event.BillingEventProducer;
import com.pragathi.billing.service.InvoiceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Testcontainers
@DisplayName("InvoiceService integration tests")
class InvoiceServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("billingdb")
            .withUsername("billing")
            .withPassword("billing123");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // Disable Kafka for this test slice
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:9999");
        registry.add("spring.autoconfigure.exclude",
                () -> "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration");
    }

    @Autowired
    private InvoiceService invoiceService;

    @MockBean
    private BillingEventProducer eventProducer;

    @Test
    @DisplayName("createInvoice persists invoice and publishes Kafka event")
    void createInvoice_persistsAndPublishesEvent() {
        CreateInvoiceRequest request = new CreateInvoiceRequest(
                UUID.randomUUID(),
                new BigDecimal("149.99"),
                "GBP",
                LocalDate.now().plusDays(30),
                "Platform subscription - June 2026"
        );

        InvoiceDto created = invoiceService.createInvoice(request);

        assertThat(created.id()).isNotNull();
        assertThat(created.invoiceNumber()).startsWith("INV-");
        assertThat(created.amount()).isEqualByComparingTo("149.99");
        assertThat(created.status()).isEqualTo(Invoice.InvoiceStatus.PENDING);
        verify(eventProducer).publish(any());
    }

    @Test
    @DisplayName("markAsPaid updates status to PAID and fires event")
    void markAsPaid_updatesStatusAndFiresEvent() {
        CreateInvoiceRequest request = new CreateInvoiceRequest(
                UUID.randomUUID(),
                new BigDecimal("75.00"),
                "GBP",
                LocalDate.now().plusDays(14),
                "Ad-hoc service fee"
        );
        InvoiceDto created = invoiceService.createInvoice(request);

        InvoiceDto paid = invoiceService.markAsPaid(created.id());

        assertThat(paid.status()).isEqualTo(Invoice.InvoiceStatus.PAID);
        // eventProducer called twice: once for create, once for pay
        verify(eventProducer, org.mockito.Mockito.times(2)).publish(any());
    }

    @Test
    @DisplayName("getInvoice returns correct invoice by ID")
    void getInvoice_returnsCorrectInvoice() {
        CreateInvoiceRequest request = new CreateInvoiceRequest(
                UUID.randomUUID(),
                new BigDecimal("200.00"),
                "GBP",
                LocalDate.now().plusDays(7),
                "Consulting - May 2026"
        );
        InvoiceDto created = invoiceService.createInvoice(request);

        InvoiceDto fetched = invoiceService.getInvoice(created.id());

        assertThat(fetched.id()).isEqualTo(created.id());
        assertThat(fetched.invoiceNumber()).isEqualTo(created.invoiceNumber());
    }
}
