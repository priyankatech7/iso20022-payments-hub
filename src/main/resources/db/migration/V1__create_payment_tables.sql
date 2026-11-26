CREATE TABLE payment (
    id               UUID PRIMARY KEY,
    idempotency_key  VARCHAR(64)    NOT NULL UNIQUE,
    uetr             UUID           NOT NULL UNIQUE,
    debtor_name      VARCHAR(140)   NOT NULL,
    debtor_iban      VARCHAR(34)    NOT NULL,
    debtor_bic       VARCHAR(11)    NOT NULL,
    creditor_name    VARCHAR(140)   NOT NULL,
    creditor_iban    VARCHAR(34)    NOT NULL,
    creditor_bic     VARCHAR(11)    NOT NULL,
    amount           NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    currency         VARCHAR(3)     NOT NULL,
    remittance_info  VARCHAR(140),
    status           VARCHAR(20)    NOT NULL,
    reject_reason    VARCHAR(255),
    created_at       TIMESTAMPTZ    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL,
    version          BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_payment_status ON payment (status);

CREATE TABLE payment_status_history (
    id           BIGSERIAL PRIMARY KEY,
    payment_id   UUID         NOT NULL REFERENCES payment (id),
    from_status  VARCHAR(20),
    to_status    VARCHAR(20)  NOT NULL,
    reason       VARCHAR(255),
    changed_at   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_history_payment ON payment_status_history (payment_id, changed_at);

CREATE TABLE outbox_event (
    id            UUID PRIMARY KEY,
    aggregate_id  UUID         NOT NULL,
    topic         VARCHAR(100) NOT NULL,
    payload       TEXT         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    published_at  TIMESTAMPTZ
);

-- Partial index: the publisher only ever scans unpublished rows.
CREATE INDEX idx_outbox_unpublished ON outbox_event (created_at) WHERE published_at IS NULL;
