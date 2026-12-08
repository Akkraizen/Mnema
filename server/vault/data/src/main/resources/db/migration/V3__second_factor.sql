CREATE TABLE second_factor (
    id SMALLINT NOT NULL PRIMARY KEY CHECK (id = 1),
    secret BYTEA NOT NULL,
    enabled BOOLEAN NOT NULL,
    last_used_step BIGINT NOT NULL
);
