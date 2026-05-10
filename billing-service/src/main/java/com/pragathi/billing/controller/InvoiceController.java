package com.pragathi.billing.controller;

import com.pragathi.billing.dto.CreateInvoiceRequest;
import com.pragathi.billing.dto.InvoiceDto;
import com.pragathi.billing.service.InvoiceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    public ResponseEntity<InvoiceDto> createInvoice(
            @Valid @RequestBody CreateInvoiceRequest request,
            UriComponentsBuilder ucb) {

        InvoiceDto created = invoiceService.createInvoice(request);
        URI location = ucb.path("/api/v1/invoices/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceDto> getInvoice(@PathVariable UUID id) {
        return ResponseEntity.ok(invoiceService.getInvoice(id));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<Page<InvoiceDto>> getCustomerInvoices(
            @PathVariable UUID customerId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(invoiceService.getCustomerInvoices(customerId, pageable));
    }

    @PatchMapping("/{id}/pay")
    public ResponseEntity<InvoiceDto> markAsPaid(@PathVariable UUID id) {
        return ResponseEntity.ok(invoiceService.markAsPaid(id));
    }
}
