CREATE TABLE attachment (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    content BYTEA NOT NULL,
    size INTEGER NOT NULL,
    updated_at BIGINT NOT NULL
);
