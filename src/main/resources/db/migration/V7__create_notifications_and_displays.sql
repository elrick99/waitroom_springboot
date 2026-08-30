CREATE TABLE notifications (
    id               UUID PRIMARY KEY,
    organization_id  UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    ticket_id        UUID REFERENCES tickets (id),
    user_id          UUID REFERENCES users (id),
    channel          VARCHAR(20) NOT NULL CHECK (channel IN ('WEBSOCKET', 'SMS', 'EMAIL', 'WHATSAPP')),
    recipient        VARCHAR(150) NOT NULL,
    subject          VARCHAR(200),
    content          VARCHAR(1000) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    sent_at          TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_organization_id ON notifications (organization_id);
CREATE INDEX idx_notifications_ticket_id ON notifications (ticket_id);
CREATE INDEX idx_notifications_status ON notifications (status);

CREATE TABLE displays (
    id                 UUID PRIMARY KEY,
    organization_id    UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name               VARCHAR(100) NOT NULL,
    location           VARCHAR(150),
    status             VARCHAR(20) NOT NULL DEFAULT 'OFFLINE' CHECK (status IN ('ONLINE', 'OFFLINE')),
    access_token_hash  VARCHAR(255) NOT NULL,
    last_ping_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_displays_access_token_hash UNIQUE (access_token_hash)
);

CREATE INDEX idx_displays_organization_id ON displays (organization_id);

CREATE TABLE display_services (
    display_id  UUID NOT NULL REFERENCES displays (id) ON DELETE CASCADE,
    service_id  UUID NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    PRIMARY KEY (display_id, service_id)
);

CREATE INDEX idx_display_services_service_id ON display_services (service_id);
