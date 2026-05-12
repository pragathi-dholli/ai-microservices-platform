CREATE SCHEMA IF NOT EXISTS billing;

CREATE TABLE billing.invoices (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID            NOT NULL,
    invoice_number VARCHAR(30)  NOT NULL UNIQUE,
    amount      NUMERIC(12, 2)  NOT NULL,
    currency    CHAR(3)         NOT NULL DEFAULT 'GBP',
    status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    due_date    DATE,
    description TEXT,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT now(),
    version     BIGINT          NOT NULL DEFAULT 0
);

CREATE INDEX idx_invoice_customer ON billing.invoices(customer_id);
CREATE INDEX idx_invoice_status   ON billing.invoices(status);
CREATE INDEX idx_invoice_due_date ON billing.invoices(due_date);
