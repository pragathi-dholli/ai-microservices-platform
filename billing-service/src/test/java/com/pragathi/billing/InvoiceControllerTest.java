package com.pragathi.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pragathi.billing.domain.Invoice;
import com.pragathi.billing.dto.CreateInvoiceRequest;
import com.pragathi.billing.dto.InvoiceDto;
import com.pragathi.billing.event.BillingEventProducer;
import com.pragathi.billing.exception.InvoiceNotFoundException;
import com.pragathi.billing.service.InvoiceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(com.pragathi.billing.controller.InvoiceController.class)
@DisplayName("InvoiceController — MockMvc tests")
class InvoiceControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean InvoiceService invoiceService;
    @MockBean BillingEventProducer billingEventProducer;  // pulled in transitively

    private static final UUID INVOICE_ID   = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID CUSTOMER_ID  = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    private InvoiceDto sampleDto() {
        return new InvoiceDto(
                INVOICE_ID,
                CUSTOMER_ID,
                "INV-2026-01001",
                new BigDecimal("149.99"),
                "GBP",
                Invoice.InvoiceStatus.PENDING,
                LocalDate.now().plusDays(30),
                "Platform subscription",
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    // ── POST /invoices ─────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/invoices with valid body creates invoice and returns 201")
    void createInvoice_valid_returns201() throws Exception {
        when(invoiceService.createInvoice(any())).thenReturn(sampleDto());

        CreateInvoiceRequest request = new CreateInvoiceRequest(
                CUSTOMER_ID,
                new BigDecimal("149.99"),
                "GBP",
                LocalDate.now().plusDays(30),
                "Platform subscription"
        );

        mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.invoiceNumber").value("INV-2026-01001"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(149.99));
    }

    @Test
    @DisplayName("POST /api/v1/invoices with negative amount returns 400")
    void createInvoice_negativeAmount_returns400() throws Exception {
        CreateInvoiceRequest request = new CreateInvoiceRequest(
                CUSTOMER_ID,
                new BigDecimal("-10.00"),
                "GBP",
                LocalDate.now().plusDays(30),
                "Bad request"
        );

        mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    @DisplayName("POST /api/v1/invoices with past due date returns 400")
    void createInvoice_pastDueDate_returns400() throws Exception {
        CreateInvoiceRequest request = new CreateInvoiceRequest(
                CUSTOMER_ID,
                new BigDecimal("100.00"),
                "GBP",
                LocalDate.now().minusDays(1),  // yesterday — fails @Future
                "Past due date"
        );

        mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dueDate").exists());
    }

    // ── GET /invoices/{id} ─────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/invoices/{id} returns invoice when found")
    void getInvoice_found_returns200() throws Exception {
        when(invoiceService.getInvoice(INVOICE_ID)).thenReturn(sampleDto());

        mockMvc.perform(get("/api/v1/invoices/{id}", INVOICE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(INVOICE_ID.toString()))
                .andExpect(jsonPath("$.invoiceNumber").value("INV-2026-01001"));
    }

    @Test
    @DisplayName("GET /api/v1/invoices/{id} returns 404 when not found")
    void getInvoice_notFound_returns404() throws Exception {
        when(invoiceService.getInvoice(any())).thenThrow(new InvoiceNotFoundException(INVOICE_ID));

        mockMvc.perform(get("/api/v1/invoices/{id}", INVOICE_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    // ── GET /invoices/customer/{customerId} ────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/invoices/customer/{id} returns paged invoices")
    void getCustomerInvoices_returns200() throws Exception {
        var page = new PageImpl<>(List.of(sampleDto()), PageRequest.of(0, 20), 1);
        when(invoiceService.getCustomerInvoices(eq(CUSTOMER_ID), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/invoices/customer/{id}", CUSTOMER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].invoiceNumber").value("INV-2026-01001"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ── PATCH /invoices/{id}/pay ───────────────────────────────────────────

    @Test
    @DisplayName("PATCH /api/v1/invoices/{id}/pay marks invoice as PAID")
    void markAsPaid_returns200() throws Exception {
        InvoiceDto paid = new InvoiceDto(
                INVOICE_ID, CUSTOMER_ID, "INV-2026-01001",
                new BigDecimal("149.99"), "GBP",
                Invoice.InvoiceStatus.PAID,
                LocalDate.now().plusDays(30), "Platform subscription",
                LocalDateTime.now(), LocalDateTime.now());

        when(invoiceService.markAsPaid(INVOICE_ID)).thenReturn(paid);

        mockMvc.perform(patch("/api/v1/invoices/{id}/pay", INVOICE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    @DisplayName("PATCH /api/v1/invoices/{id}/pay on unknown invoice returns 404")
    void markAsPaid_notFound_returns404() throws Exception {
        when(invoiceService.markAsPaid(any())).thenThrow(new InvoiceNotFoundException(INVOICE_ID));

        mockMvc.perform(patch("/api/v1/invoices/{id}/pay", INVOICE_ID))
                .andExpect(status().isNotFound());
    }
}
