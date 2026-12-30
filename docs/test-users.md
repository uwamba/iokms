# Test users and development credentials

> **Development only.** These accounts and passwords exist in the local dev Keycloak realm and the
> local dev services. They are public on purpose so anyone can run the project. Never reuse them on
> a shared, staging or production system; there, users come from the directory (OpenLDAP or
> Active Directory through Keycloak) and secrets from the environment.

## Sign-in users (Keycloak realm `iokms`)

Defined in [`deployment/keycloak/iokms-realm.json`](../deployment/keycloak/iokms-realm.json).
Sign in at http://localhost:5173.

| Username | Password | Name | Email | Realm roles | What they can do |
|---|---|---|---|---|---|
| `alice` | `alice` | Alice Uwase | alice@iokms.test | `author`, `reader` | Write and edit items, upload files, submit for review, ask questions |
| `bob` | `bob` | Bob Mugisha | bob@iokms.test | `reviewer`, `reader` | Review queue: approve or send back; read and ask |
| `diane` | `diane` | Diane Ingabire | diane@iokms.test | `admin`, `reader` | Administration: departments and types, audit log, analytics |

A user who should both write and review needs both roles; the app shows each action only to its
role, and the backend checks every call.

### Department and clearance (backend database)

The backend records a user at their **first sign-in**. Department and clearance then come from the
`app_user` table (spec D2 §4: own department or allowed group, and clearance must reach the
item's classification). State of the dev database on 2026-12-30:

| User | Department | Clearance | Set by |
|---|---|---|---|
| alice | IT | CONFIDENTIAL | [`scripts/dev-seed.sql`](../scripts/dev-seed.sql) (the `UPDATE` in its header) |
| bob | IT | CONFIDENTIAL | same |
| diane | — (until she signs in once) | default | give her a department after her first sign-in, below |

```bash
# After diane has signed in once: place her in HR with RESTRICTED clearance
PGPASSWORD=iokms psql -h 127.0.0.1 -U iokms -d iokms -c \
  "UPDATE app_user SET department_id = '00000000-0000-4000-8000-0000000000d2', clearance = 'RESTRICTED'
   WHERE display_name = 'Diane Ingabire'"
```

Department ids from the dev seed: IT `00000000-0000-4000-8000-0000000000d1`,
HR `00000000-0000-4000-8000-0000000000d2`. Clearance values: `INTERNAL` < `CONFIDENTIAL` < `RESTRICTED`.

## Keycloak administration

| What | Value |
|---|---|
| Admin console | http://localhost:8180 (realm `master`) |
| Admin user / password | `admin` / `admin` |
| Application realm | `iokms` |
| Web client | `iokms-web` (public client, code flow with PKCE S256; password grant disabled) |
| Redirect URIs | `http://localhost:5173/*` |

Users already signed in keep their Keycloak id. **Do not reset Keycloak's data to add a user**:
the backend stores these ids (for example as item owner), and a reset gives everyone new ids. Add
users to the running Keycloak instead:

```bash
KC=~/.local/share/iokms-dev/keycloak-26.8.3/bin/kcadm.sh
$KC config credentials --server http://127.0.0.1:8180 --realm master --user admin --password admin
$KC create users -r iokms -s username=eric -s firstName=Eric -s lastName=Habimana -s email=eric@iokms.test -s emailVerified=true -s enabled=true
$KC set-password -r iokms --username eric --new-password eric
$KC add-roles -r iokms --uusername eric --rolename reader --rolename author
```

Then add the same user to `iokms-realm.json`, so a fresh setup has them too.

## Development services

| Service | Address | User / password | Notes |
|---|---|---|---|
| PostgreSQL + pgvector | `127.0.0.1:5432`, database `iokms` | `iokms` / `iokms` | Integration tests use database `iokms_it` (see `scripts/it-db.sh`) |
| Redis | `127.0.0.1:6379` | none | Job queue; tests use database 15 |
| Ollama | `127.0.0.1:11434` | none | Models `qwen2.5:3b` (chat) and `nomic-embed-text` (embeddings) |
| Backend API | `http://localhost:8080/api` | Bearer token from Keycloak | Started with `java -jar backend/target/iokms-0.1.0-SNAPSHOT.jar` |
| Web app | `http://localhost:5173` | sign in as a user above | `npm run dev` (real API) or `npm run dev:mock` |

The backend reads these from environment variables with the values above as defaults
(`IOKMS_DB_URL`, `IOKMS_DB_USER`, `IOKMS_DB_PASSWORD`, `IOKMS_REDIS_HOST`, `IOKMS_OIDC_ISSUER`, …;
see `backend/src/main/resources/application.yml`).

## Mock data (`npm run dev:mock` and the frontend tests)

The mock API (`frontend/src/mocks/`) has its own sample data; you still sign in through Keycloak
with the users above.

| In the mock | Notes |
|---|---|
| Item owners Carine Mukamana and Eric Habimana | Names on sample items only; they cannot sign in |
| Departments | Human Resources, Information Technology, Finance |
| Types | Policy (HR), Disaster recovery (IT) |
| Items | Annual leave policy (published), Mail server recovery (in review), Remote work guidelines (draft), VPN outage recovery (overdue for review) |

Sample inputs that trigger special behaviour in the mock:

| Where | Input | Result |
|---|---|---|
| Ask | a question containing `invent` | a made-up citation `[9]` is removed by the answer check |
| Ask | a question containing `crash` | the model fails partway through the answer |
| Ask | words matching no published item, e.g. `xylophone quantum` | "No matching knowledge", no answer written |
| File upload | a file name containing `fail`, e.g. `fail-scan.pdf` | retried 3 times, then "Needs an administrator" |
| Audit log | "Verify chain" | reports a break at event #9 (the mock log was altered on purpose) |

The frontend tests sign in with fake tokens for alice, bob, diane and carine (`frontend/src/test/fakeAuth.ts`); no Keycloak is involved.
