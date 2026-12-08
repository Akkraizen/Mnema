CREATE TABLE account (
    id SMALLINT NOT NULL PRIMARY KEY CHECK (id = 1),
    auth_hash VARCHAR(255) NOT NULL,
    salt BYTEA NOT NULL,
    ops_limit BIGINT NOT NULL,
    mem_limit BIGINT NOT NULL,
    header BYTEA NOT NULL,
    header_revision BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    purged_through BIGINT NOT NULL
);

CREATE TABLE device (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    approved BOOLEAN NOT NULL,
    created_at BIGINT NOT NULL,
    last_seen_at BIGINT NOT NULL
);

CREATE TABLE device_session (
    token_digest VARCHAR(128) NOT NULL PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL REFERENCES device (id) ON DELETE CASCADE,
    created_at BIGINT NOT NULL
);

CREATE TABLE vault_record (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    kind INTEGER NOT NULL,
    version BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    deleted BOOLEAN NOT NULL,
    payload BYTEA,
    updated_at BIGINT NOT NULL
);

CREATE INDEX vault_record_revision ON vault_record (revision);
