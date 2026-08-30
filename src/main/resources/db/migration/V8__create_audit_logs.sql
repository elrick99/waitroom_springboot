CREATE TABLE audit_logs (
    id               UUID PRIMARY KEY,
    organization_id  UUID REFERENCES organizations (id),
    user_id          UUID REFERENCES users (id),
    action           VARCHAR(60) NOT NULL,
    entity_type      VARCHAR(60),
    entity_id        UUID,
    description      VARCHAR(500),
    ip_address       VARCHAR(45),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_organization_id ON audit_logs (organization_id);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at);
