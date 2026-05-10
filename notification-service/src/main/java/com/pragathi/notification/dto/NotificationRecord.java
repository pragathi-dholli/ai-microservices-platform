package com.pragathi.notification.dto;

import java.time.LocalDateTime;

/**
 * Immutable record of a notification that was sent (or attempted).
 * Useful for auditing, retry logic, and the health endpoint.
 */
public record NotificationRecord(
        String eventType,
        String customerId,
        String invoiceNumber,
        NotificationStatus status,
        String recipient,
        LocalDateTime sentAt,
        String errorMessage
) {

    public enum NotificationStatus {
        SENT, FAILED, SKIPPED
    }

    public static NotificationRecord sent(
            String eventType, String customerId, String invoiceNumber, String recipient) {
        return new NotificationRecord(
                eventType, customerId, invoiceNumber,
                NotificationStatus.SENT, recipient, LocalDateTime.now(), null);
    }

    public static NotificationRecord failed(
            String eventType, String customerId, String invoiceNumber,
            String recipient, String error) {
        return new NotificationRecord(
                eventType, customerId, invoiceNumber,
                NotificationStatus.FAILED, recipient, LocalDateTime.now(), error);
    }
}
