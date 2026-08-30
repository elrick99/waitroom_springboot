CREATE TABLE organizations (
    id              UUID PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    code            VARCHAR(30)  NOT NULL,
    description     VARCHAR(500),
    email           VARCHAR(150),
    phone           VARCHAR(30),
    address         VARCHAR(255),
    city            VARCHAR(100),
    country         VARCHAR(100),
    timezone        VARCHAR(50)  NOT NULL DEFAULT 'UTC',
    logo_url        VARCHAR(500),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'INACTIVE', 'ARCHIVED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_organizations_code UNIQUE (code)
);

CREATE INDEX idx_organizations_status ON organizations (status);
