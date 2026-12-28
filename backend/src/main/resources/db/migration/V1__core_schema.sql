-- Las claves foráneas incluyen tenant_id porque PostgreSQL no aplica RLS al verificarlas.

CREATE TABLE tenant (
    id         uuid        PRIMARY KEY,
    code       text        NOT NULL UNIQUE,
    name       text        NOT NULL,
    status     text        NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE app_user (
    tenant_id  uuid        NOT NULL REFERENCES tenant (id),
    id         uuid        NOT NULL,
    subject    text        NOT NULL,
    role       text        NOT NULL CHECK (role IN ('ADMIN', 'OPERATOR', 'ANALYST')),
    status     text        NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, subject)
);

CREATE TABLE customer (
    tenant_id    uuid        NOT NULL REFERENCES tenant (id),
    id           uuid        NOT NULL,
    external_ref text        NOT NULL,
    full_name    text        NOT NULL,
    status       text        NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at   timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, external_ref)
);

CREATE TABLE account (
    tenant_id   uuid           NOT NULL,
    id          uuid           NOT NULL,
    customer_id uuid           NOT NULL,
    number      text           NOT NULL,
    currency    text           NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    balance     numeric(19, 4) NOT NULL CHECK (balance >= 0),
    status      text           NOT NULL CHECK (status IN ('ACTIVE', 'BLOCKED', 'CLOSED')),
    created_at  timestamptz    NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, number),
    FOREIGN KEY (tenant_id, customer_id) REFERENCES customer (tenant_id, id)
);

CREATE INDEX account_customer_idx ON account (tenant_id, customer_id);

CREATE TABLE transaction (
    tenant_id       uuid           NOT NULL,
    id              uuid           NOT NULL,
    account_id      uuid           NOT NULL,
    direction       text           NOT NULL CHECK (direction IN ('CREDIT', 'DEBIT')),
    amount          numeric(19, 4) NOT NULL CHECK (amount > 0),
    currency        text           NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    balance_after   numeric(19, 4) NOT NULL CHECK (balance_after >= 0),
    channel         text           NOT NULL CHECK (channel IN ('ONLINE', 'MOBILE', 'BRANCH', 'ATM', 'CARD')),
    counterparty    text,
    country         text           CHECK (country ~ '^[A-Z]{2}$'),
    occurred_at     timestamptz    NOT NULL,
    idempotency_key text           NOT NULL,
    created_at      timestamptz    NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, idempotency_key),
    FOREIGN KEY (tenant_id, account_id) REFERENCES account (tenant_id, id)
);

CREATE INDEX transaction_history_idx ON transaction (tenant_id, account_id, created_at DESC, id DESC);

CREATE TABLE audit_log (
    tenant_id   uuid        NOT NULL REFERENCES tenant (id),
    id          uuid        NOT NULL,
    actor       uuid        NOT NULL,
    action      text        NOT NULL,
    entity_type text        NOT NULL,
    entity_id   uuid        NOT NULL,
    created_at  timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, id),
    FOREIGN KEY (tenant_id, actor) REFERENCES app_user (tenant_id, id)
);

CREATE INDEX audit_log_created_idx ON audit_log (tenant_id, created_at DESC);
