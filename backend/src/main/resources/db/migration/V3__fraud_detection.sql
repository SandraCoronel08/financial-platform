-- Umbrales por tenant y moneda. Sin fila se aplican los valores por defecto de la aplicación.
CREATE TABLE fraud_settings (
    tenant_id                  uuid           NOT NULL REFERENCES tenant (id),
    id                         uuid           NOT NULL,
    currency                   text           NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    history_days               integer        NOT NULL,
    min_history                integer        NOT NULL,
    unusual_amount_multiplier  numeric(6, 2)  NOT NULL,
    velocity_window_minutes    integer        NOT NULL,
    velocity_count             integer        NOT NULL,
    drain_percent              integer        NOT NULL,
    drain_min_amount           numeric(19, 4) NOT NULL,
    structuring_limit          numeric(19, 4),
    structuring_margin_percent integer        NOT NULL,
    structuring_window_hours   integer        NOT NULL,
    structuring_count          integer        NOT NULL,
    created_at                 timestamptz    NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, currency)
);

CREATE TABLE fraud_alert (
    tenant_id       uuid        NOT NULL,
    id              uuid        NOT NULL,
    transaction_id  uuid        NOT NULL,
    account_id      uuid        NOT NULL,
    risk_score      integer     NOT NULL CHECK (risk_score BETWEEN 1 AND 100),
    risk_level      text        NOT NULL CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH')),
    status          text        NOT NULL CHECK (status IN ('OPEN', 'IN_REVIEW', 'CONFIRMED', 'DISMISSED')),
    reviewed_by     uuid,
    reviewed_at     timestamptz,
    review_note     text,
    created_at      timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, transaction_id),
    FOREIGN KEY (tenant_id, transaction_id) REFERENCES transaction (tenant_id, id),
    FOREIGN KEY (tenant_id, account_id) REFERENCES account (tenant_id, id),
    FOREIGN KEY (tenant_id, reviewed_by) REFERENCES app_user (tenant_id, id),
    CHECK (status = 'OPEN' OR (reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL)),
    CHECK (status NOT IN ('CONFIRMED', 'DISMISSED') OR review_note IS NOT NULL)
);

CREATE INDEX fraud_alert_queue_idx ON fraud_alert (tenant_id, status, created_at DESC);

-- Una fila por regla activada, con los valores observados y los umbrales aplicados en ese momento.
CREATE TABLE fraud_alert_signal (
    tenant_id  uuid        NOT NULL,
    id         uuid        NOT NULL,
    alert_id   uuid        NOT NULL,
    rule       text        NOT NULL,
    score      integer     NOT NULL,
    evidence   jsonb       NOT NULL,
    created_at timestamptz NOT NULL,
    PRIMARY KEY (tenant_id, id),
    UNIQUE (tenant_id, alert_id, rule),
    FOREIGN KEY (tenant_id, alert_id) REFERENCES fraud_alert (tenant_id, id)
);

-- Las reglas consultan ventanas por fecha de la operación.
CREATE INDEX transaction_activity_idx ON transaction (tenant_id, account_id, occurred_at);

DO $$
DECLARE
    t text;
BEGIN
    FOREACH t IN ARRAY ARRAY ['fraud_settings', 'fraud_alert', 'fraud_alert_signal'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation ON %I
                        USING (tenant_id = current_tenant_id())
                        WITH CHECK (tenant_id = current_tenant_id())', t);
    END LOOP;
END
$$;

-- De una alerta solo cambia la revisión: el riesgo y la evidencia son inmutables.
GRANT SELECT, INSERT ON fraud_settings, fraud_alert, fraud_alert_signal TO "${app_role}";
GRANT UPDATE (status, reviewed_by, reviewed_at, review_note) ON fraud_alert TO "${app_role}";
GRANT UPDATE (history_days, min_history, unusual_amount_multiplier, velocity_window_minutes, velocity_count,
              drain_percent, drain_min_amount, structuring_limit, structuring_margin_percent,
              structuring_window_hours, structuring_count) ON fraud_settings TO "${app_role}";
