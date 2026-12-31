-- Outbox order (spec D5 §2): jobs leave in the order they were stored.
-- created_at cannot give that order: now() is the transaction's start time, so all jobs of one
-- transaction share it. An identity column counts up with every insert.
ALTER TABLE outbox_event ADD COLUMN position bigint GENERATED ALWAYS AS IDENTITY;

DROP INDEX outbox_event_unsent;
CREATE INDEX outbox_event_unsent ON outbox_event (position) WHERE sent_at IS NULL;
