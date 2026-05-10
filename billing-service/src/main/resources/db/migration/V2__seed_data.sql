-- V2: Insert demo seed data (dev / local only — skip in production via Flyway locations config)
-- These records support Swagger UI exploration and local testing.

INSERT INTO billing.invoices
    (id, customer_id, invoice_number, amount, currency, status, due_date, description)
VALUES
    (
        '11111111-1111-1111-1111-111111111111',
        'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
        'INV-2026-01001',
        149.99,
        'GBP',
        'PENDING',
        CURRENT_DATE + INTERVAL '30 days',
        'Platform subscription — June 2026'
    ),
    (
        '22222222-2222-2222-2222-222222222222',
        'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
        'INV-2026-01002',
        500.00,
        'GBP',
        'PAID',
        CURRENT_DATE - INTERVAL '5 days',
        'Consulting services — May 2026'
    ),
    (
        '33333333-3333-3333-3333-333333333333',
        'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
        'INV-2026-01003',
        75.00,
        'GBP',
        'OVERDUE',
        CURRENT_DATE - INTERVAL '10 days',
        'Ad-hoc support — April 2026'
    )
ON CONFLICT (invoice_number) DO NOTHING;
