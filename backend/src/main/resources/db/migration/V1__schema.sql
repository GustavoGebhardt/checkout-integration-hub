CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(180) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    role VARCHAR(40) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE offers (
    id UUID PRIMARY KEY,
    slug VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    headline VARCHAR(240) NOT NULL,
    description TEXT NOT NULL,
    price_cents INTEGER NOT NULL,
    currency VARCHAR(3) NOT NULL,
    active BOOLEAN NOT NULL
);

CREATE TABLE leads (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    phone VARCHAR(40),
    source VARCHAR(40) NOT NULL,
    consent BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_leads_email ON leads (email);
CREATE INDEX idx_leads_created_at ON leads (created_at DESC);

CREATE TABLE orders (
    id UUID PRIMARY KEY,
    public_code VARCHAR(20) NOT NULL UNIQUE,
    offer_id UUID NOT NULL REFERENCES offers (id),
    customer_name VARCHAR(120) NOT NULL,
    customer_email VARCHAR(180) NOT NULL,
    customer_document VARCHAR(20),
    amount_cents INTEGER NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(30) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    demo_scenario VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    paid_at TIMESTAMPTZ
);

CREATE INDEX idx_orders_created_at ON orders (created_at DESC);
CREATE INDEX idx_orders_status ON orders (status);

CREATE TABLE payments (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders (id),
    provider VARCHAR(30) NOT NULL,
    provider_ref VARCHAR(80) NOT NULL UNIQUE,
    method VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    amount_cents INTEGER NOT NULL,
    pix_copy_paste TEXT,
    pix_expires_at TIMESTAMPTZ,
    card_brand VARCHAR(20),
    card_last4 VARCHAR(4),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE sandbox_tokens (
    token VARCHAR(80) PRIMARY KEY,
    brand VARCHAR(20) NOT NULL,
    last4 VARCHAR(4) NOT NULL,
    decline BOOLEAN NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE webhook_receipts (
    id UUID PRIMARY KEY,
    provider VARCHAR(30) NOT NULL,
    event_id VARCHAR(120) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    error_message TEXT,
    received_at TIMESTAMPTZ NOT NULL,
    processed_at TIMESTAMPTZ,
    CONSTRAINT uq_webhook_provider_event UNIQUE (provider, event_id)
);

CREATE TABLE outbox_messages (
    id UUID PRIMARY KEY,
    event_key VARCHAR(160) NOT NULL UNIQUE,
    event_type VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_status ON outbox_messages (status, created_at);

CREATE TABLE integration_events (
    id UUID PRIMARY KEY,
    event_key VARCHAR(160) NOT NULL UNIQUE,
    event_type VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    payload TEXT NOT NULL,
    correlation_id VARCHAR(80),
    attempt_count INTEGER NOT NULL,
    max_attempts INTEGER NOT NULL,
    next_attempt_at TIMESTAMPTZ,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_events_status ON integration_events (status, created_at DESC);
CREATE INDEX idx_events_type ON integration_events (event_type);

CREATE TABLE integration_attempts (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES integration_events (id),
    attempt_number INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ
);

CREATE TABLE crm_contacts (
    id UUID PRIMARY KEY,
    email VARCHAR(180) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    stage VARCHAR(40) NOT NULL,
    external_id VARCHAR(80) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE REFERENCES orders (id),
    number VARCHAR(40) NOT NULL UNIQUE,
    amount_cents INTEGER NOT NULL,
    currency VARCHAR(3) NOT NULL,
    body TEXT NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    event_key VARCHAR(160) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    recipient VARCHAR(180) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
