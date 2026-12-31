-- Step 16: the nightly review check (spec D4 §4).

-- An owner confirming that a due item is still valid is recorded like a review decision, so the
-- trust score's "last confirmed" date moves forward.
ALTER TABLE review DROP CONSTRAINT review_decision_check;
ALTER TABLE review
    ADD CONSTRAINT review_decision_check CHECK (decision IN ('APPROVED', 'SENT_BACK', 'CONFIRMED'));

-- Messages shown in the app; an email sender may later read the same rows.
CREATE TABLE notification (
    id           uuid        PRIMARY KEY,
    recipient_id text        NOT NULL REFERENCES app_user (id),
    kind         text        NOT NULL CHECK (kind IN ('REVIEW_DUE')),
    item_id      uuid        NOT NULL REFERENCES knowledge_item (id) ON DELETE CASCADE,
    message      text        NOT NULL,
    created_at   timestamptz NOT NULL,
    read_at      timestamptz
);

CREATE INDEX notification_unread_idx ON notification (recipient_id, created_at DESC)
    WHERE read_at IS NULL;
CREATE INDEX notification_recipient_idx ON notification (recipient_id, created_at DESC);

-- The nightly check looks for published items whose review date has passed
CREATE INDEX knowledge_item_due_idx ON knowledge_item (review_due_at) WHERE status = 'PUBLISHED';
