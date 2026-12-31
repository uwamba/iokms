-- Files and their ingestion jobs (spec D3 §3, D4 §3, D6 "Ingestion jobs"; Step 12b).
-- The original stays on the file server; only its record, text chunks and vectors are stored here.

-- A file belongs to the version it was added to and to every later one. Its chunks become
-- searchable once that version is approved.
CREATE TABLE item_file (
    id             uuid        PRIMARY KEY,
    item_id        uuid        NOT NULL REFERENCES knowledge_item (id) ON DELETE CASCADE,
    version_id     uuid        NOT NULL REFERENCES knowledge_version (id) ON DELETE CASCADE,
    version_number integer     NOT NULL CHECK (version_number >= 1),
    file_key       text        NOT NULL UNIQUE,
    file_name      text        NOT NULL,
    media_type     text        NOT NULL,
    size_bytes     bigint      NOT NULL CHECK (size_bytes > 0),
    sha256         char(64)    NOT NULL,
    uploaded_by    text        NOT NULL REFERENCES app_user (id),
    created_at     timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX item_file_item ON item_file (item_id);

-- What the editor shows about each upload. The id is the job id the API returns.
CREATE TABLE ingestion_job (
    id          uuid        PRIMARY KEY,
    item_id     uuid        NOT NULL REFERENCES knowledge_item (id) ON DELETE CASCADE,
    file_id     uuid        NOT NULL REFERENCES item_file (id) ON DELETE CASCADE,
    status      text        NOT NULL
        CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED', 'DEAD_LETTER')),
    step        text        CHECK (step IN ('FETCH', 'PARSE', 'SCREEN', 'CHUNK', 'EMBED', 'INDEX')),
    attempts    integer     NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    error       text,
    chunk_count integer     CHECK (chunk_count >= 0),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX ingestion_job_item_newest ON ingestion_job (item_id, created_at DESC);

-- A chunk from a file points to it; text chunks have none. Text and file chunks of one version
-- must not collide, so the place of a chunk is (version, file, position), with "no file" counted
-- as one value.
ALTER TABLE chunk ADD COLUMN file_id uuid REFERENCES item_file (id) ON DELETE CASCADE;
ALTER TABLE chunk DROP CONSTRAINT chunk_version_id_position_key;
ALTER TABLE chunk
    ADD CONSTRAINT chunk_place UNIQUE NULLS NOT DISTINCT (version_id, file_id, position);
CREATE INDEX chunk_file ON chunk (file_id) WHERE file_id IS NOT NULL;
