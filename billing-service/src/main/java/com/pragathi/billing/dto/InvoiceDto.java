package com.pragathi.billing.dto;

import com.pragathi.billing.domain.Invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record InvoiceDto(
        UUID id,
        UUID customerId,
        String invoiceNumber,
        BigDecimal amount,
        String currency,
        Invoice.InvoiceStatus status,
        LocalDate dueDate,
        String description,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static InvoiceDto from(Invoice invoice) {
        return new InvoiceDto(
                invoice.getId(),
                invoice.getCustomerId(),
                invoice.getInvoiceNumber(),
                invoice.getAmount(),
                invoice.getCurrency(),
                invoice.getStatus(),
                invoice.getDueDate(),
                invoice.getDescription(),
                invoice.getCreatedAt(),
                invoice.getUpdatedAt()
        );
    }
}
