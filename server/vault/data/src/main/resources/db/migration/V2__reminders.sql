CREATE TABLE reminder (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    due_at BIGINT NOT NULL,
    sent_at BIGINT
);

CREATE INDEX reminder_due ON reminder (due_at);
