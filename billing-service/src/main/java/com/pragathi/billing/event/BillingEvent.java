package com.pragathi.billing.event;

import com.pragathi.billing.domain.Invoice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Domain events published to Kafka topics.
 * Consumers (e.g. notification-service) subscribe to these events.
 */
public sealed interface BillingEvent permits
        BillingEvent.InvoiceCreated,
        BillingEvent.InvoicePaid,
        BillingEvent.InvoiceOverdue {

    String eventId();
    LocalDateTime occurredAt();
    UUID invoiceId();
    UUID customerId();

    record InvoiceCreated(
            String eventId,
            LocalDateTime occurredAt,
            UUID invoiceId,
            UUID customerId,
            String invoiceNumber,
            BigDecimal amount,
            String currency
    ) implements BillingEvent {}

    record InvoicePaid(
            String eventId,
            LocalDateTime occurredAt,
            UUID invoiceId,
            UUID customerId,
            String invoiceNumber,
            BigDecimal amount
    ) implements BillingEvent {}

    record InvoiceOverdue(
            String eventId,
            LocalDateTime occurredAt,
            UUID invoiceId,
            UUID customerId,
            String invoiceNumber,
            BigDecimal amount,
            long daysOverdue
    ) implements BillingEvent {}

    static InvoiceCreated invoiceCreated(Invoice invoice) {
        return new InvoiceCreated(
                UUID.randomUUID().toString(),
                LocalDateTime.now(),
                invoice.getId(),
                invoice.getCustomerId(),
                invoice.getInvoiceNumber(),
                invoice.getAmount(),
                invoice.getCurrency()
        );
    }

    static InvoicePaid invoicePaid(Invoice invoice) {
        return new InvoicePaid(
                UUID.randomUUID().toString(),
                LocalDateTime.now(),
                invoice.getId(),
                invoice.getCustomerId(),
                invoice.getInvoiceNumber(),
                invoice.getAmount()
        );
    }
}
