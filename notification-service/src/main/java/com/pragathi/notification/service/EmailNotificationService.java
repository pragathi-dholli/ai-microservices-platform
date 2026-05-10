package com.pragathi.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:noreply@ai-platform.com}")
    private String fromAddress;

    // In a real system, customerId would be resolved to an email via a customer-service call or DB lookup.
    // Here we simulate the email address for demonstration.
    private String resolveEmail(String customerId) {
        return "customer+" + customerId.substring(0, 8) + "@example.com";
    }

    @Async
    public void sendInvoiceCreatedNotification(
            String customerId, String invoiceNumber, String amount, String currency) {
        String to = resolveEmail(customerId);
        String subject = "Invoice %s has been raised".formatted(invoiceNumber);
        String body = """
                Dear Customer,
                
                A new invoice has been raised for your account.
                
                Invoice Number : %s
                Amount         : %s %s
                
                Please log in to your account to review and pay this invoice.
                
                Kind regards,
                The Billing Team
                """.formatted(invoiceNumber, amount, currency);

        send(to, subject, body);
    }

    @Async
    public void sendPaymentConfirmation(
            String customerId, String invoiceNumber, String amount) {
        String to = resolveEmail(customerId);
        String subject = "Payment received for invoice %s".formatted(invoiceNumber);
        String body = """
                Dear Customer,
                
                We have received your payment. Thank you!
                
                Invoice Number : %s
                Amount Paid    : %s
                Status         : PAID
                
                Kind regards,
                The Billing Team
                """.formatted(invoiceNumber, amount);

        send(to, subject, body);
    }

    @Async
    public void sendOverdueNotification(
            String customerId, String invoiceNumber, long daysOverdue) {
        String to = resolveEmail(customerId);
        String subject = "Action required: Invoice %s is overdue".formatted(invoiceNumber);
        String body = """
                Dear Customer,
                
                This is a reminder that invoice %s is now %d day(s) overdue.
                
                Please make payment at your earliest convenience to avoid any service interruptions.
                
                Kind regards,
                The Billing Team
                """.formatted(invoiceNumber, daysOverdue);

        send(to, subject, body);
    }

    private void send(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("Email sent to={}, subject='{}'", to, subject);
        } catch (MailException e) {
            log.error("Failed to send email to={}: {}", to, e.getMessage(), e);
        }
    }
}
