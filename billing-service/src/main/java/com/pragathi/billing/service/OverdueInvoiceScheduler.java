package com.pragathi.billing.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job that scans for PENDING invoices past their due date,
 * transitions them to OVERDUE, and publishes a Kafka event per invoice
 * so the notification-service can alert each customer automatically.
 *
 * Default schedule: daily at 06:00 UTC.
 * Override via:  app.scheduler.overdue-check-cron in application.yml
 *                or the OVERDUE_CHECK_CRON env variable.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OverdueInvoiceScheduler {

    private final InvoiceService invoiceService;

    /**
     * Runs once per day at 06:00 UTC.
     *
     * cron format:  second  minute  hour  day  month  weekday
     *               0       0       6     *    *      *
     */
    @Scheduled(
            cron     = "${app.scheduler.overdue-check-cron:0 0 6 * * *}",
            zone     = "UTC"
    )
    public void checkOverdueInvoices() {
        log.info("=== Overdue invoice check starting ===");
        long start = System.currentTimeMillis();
        try {
            invoiceService.markOverdueInvoices();
            long elapsed = System.currentTimeMillis() - start;
            log.info("=== Overdue invoice check complete in {}ms ===", elapsed);
        } catch (Exception ex) {
            log.error("Overdue invoice check failed after {}ms",
                    System.currentTimeMillis() - start, ex);
        }
    }
}
