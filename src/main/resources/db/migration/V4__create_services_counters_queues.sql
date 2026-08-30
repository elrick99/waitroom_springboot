CREATE TABLE services (
    id                       UUID PRIMARY KEY,
    organization_id          UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name                     VARCHAR(150) NOT NULL,
    code                     VARCHAR(30)  NOT NULL,
    description              VARCHAR(500),
    prefix                   VARCHAR(10)  NOT NULL,
    status                   VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    priority_enabled         BOOLEAN NOT NULL DEFAULT FALSE,
    priority_ratio           INT NOT NULL DEFAULT 3,
    estimated_service_time   INT NOT NULL DEFAULT 10,
    ticket_reset_strategy    VARCHAR(20) NOT NULL DEFAULT 'DAILY'
        CHECK (ticket_reset_strategy IN ('NONE', 'DAILY', 'MONTHLY')),
    ticket_start_number      INT NOT NULL DEFAULT 1,
    ticket_number_padding    INT NOT NULL DEFAULT 3,
    no_show_timeout_seconds  INT,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_services_org_code UNIQUE (organization_id, code),
    CONSTRAINT uq_services_org_prefix UNIQUE (organization_id, prefix)
);

CREATE INDEX idx_services_organization_id ON services (organization_id);

CREATE TABLE counters (
    id                UUID PRIMARY KEY,
    organization_id   UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name              VARCHAR(100) NOT NULL,
    code              VARCHAR(30)  NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'OFFLINE'
        CHECK (status IN ('AVAILABLE', 'BUSY', 'PAUSED', 'OFFLINE')),
    current_agent_id  UUID REFERENCES users (id),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_counters_org_code UNIQUE (organization_id, code)
);

-- Un agent ne peut être connecté qu'à un seul guichet à la fois.
CREATE UNIQUE INDEX uq_counters_current_agent ON counters (current_agent_id) WHERE current_agent_id IS NOT NULL;
CREATE INDEX idx_counters_organization_id ON counters (organization_id);

CREATE TABLE counter_services (
    counter_id  UUID NOT NULL REFERENCES counters (id) ON DELETE CASCADE,
    service_id  UUID NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    PRIMARY KEY (counter_id, service_id)
);

CREATE INDEX idx_counter_services_service_id ON counter_services (service_id);

CREATE TABLE queues (
    id               UUID PRIMARY KEY,
    organization_id  UUID NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    service_id       UUID NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    status           VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'CLOSED')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_queues_service_id UNIQUE (service_id)
);

CREATE INDEX idx_queues_organization_id ON queues (organization_id);
