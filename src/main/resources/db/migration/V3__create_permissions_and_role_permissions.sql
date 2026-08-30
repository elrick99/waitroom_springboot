CREATE TABLE permissions (
    id          UUID PRIMARY KEY,
    code        VARCHAR(60) NOT NULL,
    category    VARCHAR(30) NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uq_permissions_code UNIQUE (code)
);

CREATE TABLE role_permissions (
    id              UUID PRIMARY KEY,
    role            VARCHAR(20) NOT NULL
        CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'MANAGER', 'AGENT', 'RECEPTIONIST', 'DISPLAY')),
    permission_id   UUID NOT NULL REFERENCES permissions (id) ON DELETE CASCADE,
    organization_id UUID REFERENCES organizations (id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- organization_id NULL = mapping par défaut global ; renseigné = surcharge propre à l'organisation.
-- Deux index partiels (plutôt que NULLS NOT DISTINCT) pour rester compatible avec toute version de PostgreSQL.
CREATE UNIQUE INDEX uq_role_permissions_global ON role_permissions (role, permission_id) WHERE organization_id IS NULL;
CREATE UNIQUE INDEX uq_role_permissions_org ON role_permissions (role, permission_id, organization_id) WHERE organization_id IS NOT NULL;

CREATE INDEX idx_role_permissions_role ON role_permissions (role);
CREATE INDEX idx_role_permissions_org ON role_permissions (organization_id);
