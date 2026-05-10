package com.pragathi.billing.service;

import com.pragathi.billing.domain.Invoice;
import com.pragathi.billing.dto.CreateInvoiceRequest;
import com.pragathi.billing.dto.InvoiceDto;
import com.pragathi.billing.event.BillingEvent;
import com.pragathi.billing.event.BillingEventProducer;
import com.pragathi.billing.exception.InvoiceNotFoundException;
import com.pragathi.billing.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final BillingEventProducer eventProducer;
    private final InvoiceNumberGenerator invoiceNumberGenerator;

    @Transactional
    public InvoiceDto createInvoice(CreateInvoiceRequest request) {
        log.info("Creating invoice for customerId={}", request.customerId());

        Invoice invoice = Invoice.builder()
                .customerId(request.customerId())
                .invoiceNumber(invoiceNumberGenerator.next())
                .amount(request.amount())
                .currency(request.currency())
                .status(Invoice.InvoiceStatus.PENDING)
                .dueDate(request.dueDate())
                .description(request.description())
                .build();

        invoice = invoiceRepository.save(invoice);

        // Publish event to Kafka - notification-service will consume this
        eventProducer.publish(BillingEvent.invoiceCreated(invoice));

        log.info("Invoice created, id={}, invoiceNumber={}", invoice.getId(), invoice.getInvoiceNumber());
        return InvoiceDto.from(invoice);
    }

    @Transactional
    public InvoiceDto markAsPaid(UUID invoiceId) {
        Invoice invoice = findInvoiceOrThrow(invoiceId);

        if (invoice.getStatus() == Invoice.InvoiceStatus.PAID) {
            log.warn("Invoice {} is already paid", invoiceId);
            return InvoiceDto.from(invoice);
        }

        invoice.setStatus(Invoice.InvoiceStatus.PAID);
        invoice = invoiceRepository.save(invoice);

        // Notify downstream services via Kafka
        eventProducer.publish(BillingEvent.invoicePaid(invoice));

        log.info("Invoice {} marked as PAID", invoiceId);
        return InvoiceDto.from(invoice);
    }

    public InvoiceDto getInvoice(UUID invoiceId) {
        return InvoiceDto.from(findInvoiceOrThrow(invoiceId));
    }

    public Page<InvoiceDto> getCustomerInvoices(UUID customerId, Pageable pageable) {
        return invoiceRepository
                .findByCustomerIdOrderByCreatedAtDesc(customerId, pageable)
                .map(InvoiceDto::from);
    }

    @Transactional
    public void markOverdueInvoices() {
        List<Invoice> overdue = invoiceRepository.findByStatusAndDueDateBefore(
                Invoice.InvoiceStatus.PENDING, LocalDate.now());

        log.info("Marking {} invoices as OVERDUE", overdue.size());

        overdue.forEach(invoice -> {
            invoice.setStatus(Invoice.InvoiceStatus.OVERDUE);
            long daysOverdue = LocalDate.now().toEpochDay() - invoice.getDueDate().toEpochDay();

            eventProducer.publish(new BillingEvent.InvoiceOverdue(
                    UUID.randomUUID().toString(),
                    java.time.LocalDateTime.now(),
                    invoice.getId(),
                    invoice.getCustomerId(),
                    invoice.getInvoiceNumber(),
                    invoice.getAmount(),
                    daysOverdue
            ));
        });

        invoiceRepository.saveAll(overdue);
    }

    private Invoice findInvoiceOrThrow(UUID invoiceId) {
        return invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
    }
}
