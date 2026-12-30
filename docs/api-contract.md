# API contract used by the frontend

Status: **proposal from the frontend (Step 11), to confirm in backend Step 8.**
Source: spec D6 §1–3 and the backend domain (`taxonomy`, `knowledge`, `access`).
The frontend checks every response against these shapes (Zod in `frontend/src/features/*/api.ts`), so a change here must be made on both sides.
The mock API in `frontend/src/mocks/` implements this contract.

All paths are under `/api` and need `Authorization: Bearer <Keycloak access token>`.
JSON names are camelCase. Enum values are the Java enum names. Times are ISO-8601 UTC strings.

## Errors (D6 §3)

```json
{ "code": "FIELD_INVALID", "message": "Plain words", "requestId": "…", "details": [{ "field": "recovery_time_hours", "reason": "must be a number" }] }
```

`details` uses the domain's `FieldError(field, reason)`. Besides type field keys, `field` may be `title`.
Status codes: 401, 403, 404 (also for hidden items), 409 (state refuses the move, or stale `revision`), 422, 503.

## Me

`GET /me` → `{ id, username, displayName, department, roles: string[], clearance: "INTERNAL" | "CONFIDENTIAL" | "RESTRICTED" }`

`id` is the Keycloak subject (`sub`), the same value as `ownerId` on items.

## Types

`GET /types` → the knowledge types the user may use. D6 lists only the write endpoints; the editor needs this read.

```json
[{ "id": "…", "departmentId": "…", "name": "Disaster recovery", "reviewCycleDays": 180,
   "fields": [{ "key": "recovery_time_hours", "label": "Recovery time (hours)", "type": "NUMBER", "required": true, "choices": [] }] }]
```

`type` is one of `TEXT NUMBER DATE CHOICE PERSON LINK FILE`. `choices` is empty except for `CHOICE`.

## Items

`ItemSummary`: `{ id, title, typeId, typeName, status, ownerId, ownerName, updatedAt }`
`status` is one of `DRAFT IN_REVIEW PUBLISHED DUE_FOR_REVIEW ARCHIVED`.

`ItemDetail`:

```json
{ "id": "…", "title": "…", "typeId": "…", "typeName": "…", "status": "DRAFT",
  "ownerId": "…", "ownerName": "…", "updatedAt": "…", "revision": 3,
  "policy": { "visibility": "ORGANIZATION | DEPARTMENT | GROUPS", "classification": "INTERNAL | CONFIDENTIAL | RESTRICTED", "allowedGroups": [] },
  "published": { "number": 1, "content": "…", "fieldValues": { "key": "value" } },
  "draft": null }
```

`published` is the live version (null if never approved). `draft` is the version being worked on, only when it is newer than the published one.

| Call | Body | Answer |
|---|---|---|
| `GET /items?status=&page=0&size=20` | — | `{ items: ItemSummary[], total }` |
| `GET /items/{id}` | — | `ItemDetail` |
| `POST /items` | `{ typeId, title, content, fieldValues, policy }` | 201 `ItemDetail` (status `DRAFT`, version 1) |
| `PUT /items/{id}` | `{ title, content, fieldValues, policy, revision }` | `ItemDetail`. In `DRAFT` it replaces the draft (`updateDraft`); in `PUBLISHED` it starts a new draft version (`edit`). |
| `POST /items/{id}/submit` | — | `ItemDetail` |
| `POST /items/{id}/approve` | — | `ItemDetail` |
| `POST /items/{id}/reject` | `{ comment? }` | `ItemDetail` (`sendBack`, back to `DRAFT`) |
| `GET /reviews` | — | `{ items: ItemSummary[], total }`: items `IN_REVIEW` that the user may review |

`fieldValues` holds strings only, as `Map<String, String>` in the domain; blank values may be left out.
`policy.allowedGroups` is non-empty only for `GROUPS`.

## Files and ingestion jobs (Step 13)

| Call | Body | Answer |
|---|---|---|
| `POST /items/{id}/files` | multipart form, field `file` | **202** `{ jobId, fileId, fileName }`, as soon as the file is stored and the job queued (D4 §3) |
| `GET /ingestions/{jobId}` | — | `IngestionJob` |
| `GET /items/{id}/ingestions` | — | `IngestionJob[]`, newest first. Not in D6; needed to show job status after a reload. |

`IngestionJob`:

```json
{ "id": "…", "itemId": "…", "fileName": "runbook.pdf", "sizeBytes": 48213,
  "status": "QUEUED | RUNNING | SUCCEEDED | FAILED | DEAD_LETTER",
  "step": "FETCH | PARSE | SCREEN | CHUNK | EMBED | INDEX",
  "attempts": 1, "maxAttempts": 5, "error": null, "chunkCount": null,
  "createdAt": "…", "updatedAt": "…" }
```

- `step` is the pipeline step running or last reached (D3 §3); null while `QUEUED`.
- `FAILED` means a retry is planned; `DEAD_LETTER` means the retries are used up and an administrator must act.
- `error` is plain words for the user, never a stack trace. `chunkCount` is set when `SUCCEEDED`.
- A refused file answers 422 with `details: [{ "field": "file", "reason": "…" }]`. The frontend checks the same limits first: at most 50 MB; types PDF, DOCX, ODT, TXT, MD, HTML, CSV.

## Ask (Step 15)

`POST /ask` with `{ "question": "…" }` and `Accept: text/event-stream`. The answer is server-sent events (D6 §2), in this order:

| Event | `data` (JSON) |
|---|---|
| `sources` | `{ "passages": [Passage] }`, sent first. An empty list means no allowed passage matches; then no `token` follows and the model is not called. |
| `token` | `{ "text": "a few words" }`, repeated |
| `done` | `{ "citations": ["passageId"], "removedCitations": 0, "warnings": ["plain words"] }` |
| `error` | the usual error body (`code`, `message`, `requestId`), if the model or a dependency fails mid-stream |

`Passage`:

```json
{ "id": "…", "itemId": "…", "itemTitle": "…", "versionNumber": 2, "excerpt": "…", "score": 0.83,
  "trust": { "value": 0.86, "badge": "HIGH | MEDIUM | LOW",
             "factors": [{ "kind": "FRESHNESS | VERIFICATION | SOURCE_AUTHORITY | USAGE_FEEDBACK | COMPLETENESS", "score": 0.9, "explanation": "…" }] } }
```

- The answer cites passages as `[1]`, `[2]`, … by their position in `sources`.
- `citations` lists the passages the answer really cites after the answer check (D7 §1). A marker that points to no passage is left out of `citations` and counted in `removedCitations`; the frontend then hides that marker.
- `trust` is the backend's `TrustScore` (badge thresholds 0.75 and 0.50; `LOW` shows a warning).
- An error before the stream starts (401, 403, 503, …) is a normal JSON error response, not a stream.

## Administration (Step 17)

All need the `admin` realm role (403 otherwise).

### Departments and types

| Call | Body | Answer |
|---|---|---|
| `GET /departments` | — | `[{ "id", "name", "typeCount" }]` |
| `POST /departments/{id}/types` | `TypeInput` | 201 `KnowledgeType` (shape under **Types**) |
| `PUT /types/{id}` | `TypeInput` | `KnowledgeType` |

`TypeInput`: `{ "name", "reviewCycleDays", "fields": [{ "key", "label", "type", "required", "choices" }] }`, fields in display order.

422 `details` use these `field` paths and reasons (the frontend checks the same first):

| `field` | `reason` | Domain rule |
|---|---|---|
| `name` | `is required` | `KnowledgeType`: name not blank |
| `reviewCycleDays` | `must be at least 1 day` | `KnowledgeType`: positive |
| `fields[i].label` | `is required` | `FieldDefinition`: label not blank |
| `fields[i].key` | `must be snake_case, e.g. recovery_time_hours` | `FieldDefinition`: `[a-z][a-z0-9_]*` |
| `fields[i].key` | `is used by another field` | `KnowledgeType`: unique keys |
| `fields[i].choices` | `needs at least one choice` / `may only be set for a choice field` / `must not repeat or be blank` | `FieldDefinition` choices rules |
| `fields[i].key` | `cannot change once items may use it` | on `PUT`: a key already in the type keeps its value; labels may be renamed |

### Audit log (D5 §5)

| Call | Answer |
|---|---|
| `GET /audit?action=&page=0&size=50` | `{ "events": [AuditEvent], "total" }`, newest first |
| `GET /audit/check` | `{ "eventsChecked", "intact", "firstBreakAt", "reason" }` — the domain's `ChainCheck`; `firstBreakAt` 0 and `reason` null when intact; `reason` is `SEQUENCE_GAP`, `BROKEN_LINK` or `HASH_MISMATCH` |

`AuditEvent`: `{ "sequence", "occurredAt", "actor", "actorName", "action", "subject", "requestId" }` — `actorName` may be null; `requestId` is empty for worker jobs.

### Analytics

`GET /analytics?days=30`:

```json
{ "periodDays": 30,
  "questionsPerDay": [{ "date": "2026-12-01", "count": 12 }],
  "outcomes": { "answered": 280, "nothingFound": 31, "failed": 4 },
  "itemsByStatus": { "DRAFT": 3, "IN_REVIEW": 1, "PUBLISHED": 12, "DUE_FOR_REVIEW": 2, "ARCHIVED": 5 },
  "trustBadges": { "HIGH": 9, "MEDIUM": 4, "LOW": 1 },
  "overdueItems": [{ "id": "…", "title": "…", "ownerName": "…", "dueSince": "2026-08-20", "daysOverdue": 131 }] }
```

`questionsPerDay` has one entry per day of the period, zeros included. `trustBadges` counts published items by badge.

## Roles in the dev realm

`reader`, `author`, `reviewer`, `admin` (realm roles, in the access token's `realm_access.roles`). Test users: alice (author), bob (reviewer), diane (admin).
The frontend uses them only to show or hide buttons; the backend decides.
