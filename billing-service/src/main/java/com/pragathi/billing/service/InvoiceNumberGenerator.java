package com.pragathi.billing.service;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class InvoiceNumberGenerator {
    private final AtomicLong counter = new AtomicLong(1000);

    public String next() {
        int year = LocalDate.now().getYear();
        return "INV-%d-%05d".formatted(year, counter.getAndIncrement());
    }
}
