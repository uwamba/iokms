-- IOKMS core tables (spec D5 §1, plus outbox_event from D5 §2).
-- Enum-like columns hold the Java enum names and are checked, so bad values cannot be stored.

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE department (
    id          uuid        PRIMARY KEY,
    name        text        NOT NULL UNIQUE,
    description text        NOT NULL DEFAULT '',
    active      boolean     NOT NULL DEFAULT true,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE knowledge_type (
    id                uuid    PRIMARY KEY,
    department_id     uuid    NOT NULL REFERENCES department (id),
    name              text    NOT NULL,
    field_schema      jsonb   NOT NULL DEFAULT '[]',
    review_cycle_days integer NOT NULL CHECK (review_cycle_days > 0),
    UNIQUE (department_id, name)
);

-- id is the Keycloak subject id, so the domain's UserId is the key itself (agreed in Step 7)
CREATE TABLE app_user (
    id            text PRIMARY KEY,
    department_id uuid REFERENCES department (id),
    display_name  text NOT NULL DEFAULT '',
    role          text NOT NULL DEFAULT 'EMPLOYEE',
    clearance     text NOT NULL DEFAULT 'INTERNAL'
        CHECK (clearance IN ('INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'))
);

CREATE TABLE knowledge_item (
    id               uuid             PRIMARY KEY,
    type_id          uuid             NOT NULL REFERENCES knowledge_type (id),
    owner_id         text             NOT NULL REFERENCES app_user (id),
    title            text             NOT NULL,
    status           text             NOT NULL
        CHECK (status IN ('DRAFT', 'IN_REVIEW', 'PUBLISHED', 'DUE_FOR_REVIEW', 'ARCHIVED')),
    published_number integer          NOT NULL DEFAULT 0 CHECK (published_number >= 0),
    review_due_at    timestamptz,
    trust_score      double precision CHECK (trust_score BETWEEN 0 AND 1),
    revision         bigint           NOT NULL DEFAULT 0
);

CREATE TABLE access_policy (
    id             uuid   PRIMARY KEY,
    item_id        uuid   NOT NULL UNIQUE REFERENCES knowledge_item (id) ON DELETE CASCADE,
    visibility     text   NOT NULL CHECK (visibility IN ('ORGANIZATION', 'DEPARTMENT', 'GROUPS')),
    classification text   NOT NULL
        CHECK (classification IN ('INTERNAL', 'CONFIDENTIAL', 'RESTRICTED')),
    allowed_groups text[] NOT NULL DEFAULT '{}',
    allowed_roles  text[] NOT NULL DEFAULT '{}'
);

CREATE TABLE knowledge_version (
    id           uuid     PRIMARY KEY,
    item_id      uuid     NOT NULL REFERENCES knowledge_item (id) ON DELETE CASCADE,
    number       integer  NOT NULL CHECK (number >= 1),
    content      text     NOT NULL,
    fields       jsonb    NOT NULL DEFAULT '{}',
    content_hash char(64) NOT NULL,
    file_key     text,
    UNIQUE (item_id, number)
);

CREATE TABLE review (
    id          uuid        PRIMARY KEY,
    version_id  uuid        NOT NULL REFERENCES knowledge_version (id) ON DELETE CASCADE,
    reviewer_id text        NOT NULL REFERENCES app_user (id),
    decision    text        NOT NULL CHECK (decision IN ('APPROVED', 'SENT_BACK')),
    comment     text        NOT NULL DEFAULT '',
    decided_at  timestamptz NOT NULL
);

-- Each chunk carries a copy of its item's access rules, so retrieval filters without a join (D5 §1)
CREATE TABLE chunk (
    id             uuid        PRIMARY KEY,
    version_id     uuid        NOT NULL REFERENCES knowledge_version (id) ON DELETE CASCADE,
    item_id        uuid        NOT NULL REFERENCES knowledge_item (id) ON DELETE CASCADE,
    position       integer     NOT NULL CHECK (position >= 0),
    text           text        NOT NULL,
    embedding      vector(768),
    model          text        NOT NULL,
    published      boolean     NOT NULL DEFAULT false,
    visibility     text        NOT NULL CHECK (visibility IN ('ORGANIZATION', 'DEPARTMENT', 'GROUPS')),
    classification text        NOT NULL
        CHECK (classification IN ('INTERNAL', 'CONFIDENTIAL', 'RESTRICTED')),
    department_id  uuid        NOT NULL,
    allowed_groups text[]      NOT NULL DEFAULT '{}',
    UNIQUE (version_id, position)
);

-- No foreign key on actor_id: the log must outlive the erasure of a user (spec D8 §2)
CREATE TABLE audit_event (
    sequence    bigint      PRIMARY KEY CHECK (sequence >= 1),
    occurred_at timestamptz NOT NULL,
    actor_id    text        NOT NULL,
    action      text        NOT NULL,
    subject     text        NOT NULL,
    request_id  text        NOT NULL DEFAULT '',
    prev_hash   text        NOT NULL,
    hash        char(64)    NOT NULL
);

CREATE TABLE outbox_event (
    id           uuid        PRIMARY KEY,
    event_type   text        NOT NULL,
    aggregate_id uuid        NOT NULL,
    payload      jsonb       NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    sent_at      timestamptz
);
