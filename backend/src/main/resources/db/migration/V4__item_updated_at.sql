-- When an item last changed, for lists sorted by recent work (docs/api-contract.md: updatedAt)
ALTER TABLE knowledge_item ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX knowledge_item_owner_updated ON knowledge_item (owner_id, updated_at DESC);
