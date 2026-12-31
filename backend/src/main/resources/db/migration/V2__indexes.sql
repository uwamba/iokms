-- One index per frequent query (spec D5 §4).

-- Vector search: nearest embeddings to the question (approximate; recall measured in D11)
CREATE INDEX chunk_embedding_hnsw ON chunk USING hnsw (embedding vector_cosine_ops);

-- Keyword search: full-text match on chunk text.
-- 'simple' configuration: no language stemming, because content mixes Kinyarwanda, English
-- and French. The search query must use the same expression to hit this index.
CREATE INDEX chunk_text_fts ON chunk USING gin (to_tsvector('simple', text));

-- Access filter: B-tree on the scalar access columns, GIN on the group list
CREATE INDEX chunk_access ON chunk (published, classification, visibility, department_id);
CREATE INDEX chunk_allowed_groups ON chunk USING gin (allowed_groups);

-- Relay polling: only unsent outbox rows
CREATE INDEX outbox_event_unsent ON outbox_event (created_at) WHERE sent_at IS NULL;

-- Audit check: read events in time order
CREATE INDEX audit_event_occurred_at ON audit_event (occurred_at);
