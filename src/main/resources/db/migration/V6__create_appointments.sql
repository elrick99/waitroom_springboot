CREATE TABLE appointments (
    id               UUID PRIMARY KEY,
    organization_id  UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    service_id       UUID NOT NULL REFERENCES services (id),
    customer_name    VARCHAR(150) NOT NULL,
    customer_phone   VARCHAR(30)  NOT NULL,
    customer_email   VARCHAR(150),
    scheduled_at     TIMESTAMPTZ NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED'
        CHECK (status IN ('SCHEDULED', 'CONFIRMED', 'ARRIVED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    ticket_id        UUID REFERENCES tickets (id),
    notes            VARCHAR(500),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_appointments_organization_id ON appointments (organization_id);
CREATE INDEX idx_appointments_service_scheduled ON appointments (service_id, scheduled_at);
CREATE UNIQUE INDEX uq_appointments_ticket_id ON appointments (ticket_id) WHERE ticket_id IS NOT NULL;

-- Referme la référence circulaire ouverte en V5 (tickets.appointment_id -> appointments.id).
ALTER TABLE tickets
    ADD CONSTRAINT fk_tickets_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id);

CREATE INDEX idx_tickets_appointment_id ON tickets (appointment_id) WHERE appointment_id IS NOT NULL;
