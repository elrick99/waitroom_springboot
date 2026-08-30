CREATE TABLE ticket_sequences (
    id               UUID PRIMARY KEY,
    organization_id  UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    service_id       UUID NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    period_key       VARCHAR(20) NOT NULL,
    last_number      INT NOT NULL DEFAULT 0,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ticket_sequences UNIQUE (service_id, period_key)
);

CREATE TABLE tickets (
    id              UUID PRIMARY KEY,
    ticket_number   VARCHAR(20) NOT NULL,
    organization_id UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    service_id      UUID NOT NULL REFERENCES services (id),
    queue_id        UUID NOT NULL REFERENCES queues (id),
    counter_id      UUID REFERENCES counters (id),
    customer_name   VARCHAR(150),
    customer_phone  VARCHAR(30),
    priority        VARCHAR(20) NOT NULL DEFAULT 'NORMAL' CHECK (priority IN ('NORMAL', 'PRIORITY', 'URGENT')),
    status          VARCHAR(20) NOT NULL DEFAULT 'WAITING'
        CHECK (status IN ('WAITING', 'CALLED', 'IN_SERVICE', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    position        INT,
    appointment_id  UUID, -- FK ajoutée en V6 (référence circulaire avec appointments.ticket_id)
    served_by       UUID REFERENCES users (id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    called_at       TIMESTAMPTZ,
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    cancelled_at    TIMESTAMPTZ,
    version         INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_tickets_organization_id ON tickets (organization_id);
CREATE INDEX idx_tickets_service_status ON tickets (service_id, status);
CREATE INDEX idx_tickets_queue_status ON tickets (queue_id, status);
CREATE INDEX idx_tickets_counter_id ON tickets (counter_id);
CREATE INDEX idx_tickets_org_ticket_number ON tickets (organization_id, ticket_number);

-- Accélère la sélection du prochain ticket éligible (SELECT ... FOR UPDATE SKIP LOCKED).
CREATE INDEX idx_tickets_waiting_by_service ON tickets (service_id, priority, created_at) WHERE status = 'WAITING';

CREATE TABLE ticket_transfers (
    id               UUID PRIMARY KEY,
    ticket_id        UUID NOT NULL REFERENCES tickets (id) ON DELETE CASCADE,
    from_service_id  UUID NOT NULL REFERENCES services (id),
    to_service_id    UUID NOT NULL REFERENCES services (id),
    from_agent_id    UUID REFERENCES users (id),
    to_agent_id      UUID REFERENCES users (id),
    from_counter_id  UUID REFERENCES counters (id),
    reason           VARCHAR(255),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ticket_transfers_ticket_id ON ticket_transfers (ticket_id);
