# IOKMS Implementation Plan

Source: `docs/IOKMS Software Design Specification.pdf` (D1–D8).
Started: 2026-12-15.

## 1. How we work

1. Every step starts with a **description**: its goal, the classes and methods it adds, and when it counts as done.
2. Nothing is written until the step is **agreed**.
3. Next come the **code and commands**, then the **run** with its real output.
4. A step is finished only when its quality checks pass: `mvn verify` for the backend, `npm run check` for the frontend.
5. Design rules: SOLID; dependencies point inward (domain ← application ← adapters); every outside system sits behind a port.

## 2. Technology stack

### Backend

| Concern | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5.x (modular monolith; API mode and worker mode) |
| Build and packages | Maven 3.9 |
| Database | PostgreSQL 16 + pgvector (HNSW), full-text search (GIN) |
| Migrations | Flyway |
| Persistence | Spring Data JPA / Hibernate |
| File storage | Shared folder on the independent file server (NFS/SMB mount), behind the `FileStore` port |
| Cache, sessions, job queue | Redis |
| AI | Ollama (local), called through a plain HTTP client |
| Document parsing | Apache Tika |
| Security | Spring Security (OAuth2 resource server), Keycloak, OpenLDAP |
| API | REST + JSON, server-sent events for `/api/ask`, springdoc-openapi |

### Frontend

| Concern | Technology |
|---|---|
| Language | TypeScript (strict) |
| Framework | React 19 + Vite (single-page app) |
| Styling | Tailwind CSS v4 |
| Components | shadcn/ui (copied into `src/components/ui/`), lucide-react icons |
| Routing | React Router |
| Server data | TanStack Query |
| Login | react-oidc-context (Keycloak OIDC) |
| Forms | React Hook Form + Zod |
| Streaming | fetch() + a small server-sent-events parser (`frontend/src/features/ask/sse.ts`) |
| API types | openapi-typescript (generated from springdoc) |
| Runtime | Node.js 22 LTS |

### Deployment

Docker, Docker Compose (one stack per environment: dev, test, staging, prod), and Nginx as the reverse proxy and only entry point (TLS).

## 3. Folder structure

```
java/
├── backend/                     Spring Boot application (Maven)
│   ├── pom.xml
│   └── src/
│       ├── main/java/rw/ulk/iokms/<module>/
│       │   ├── domain/                entities, rules, ports, events (pure Java)
│       │   ├── application/           use cases
│       │   └── adapter/in/web/        REST controllers, DTOs
│       │       adapter/out/persistence/ JPA, mappers
│       ├── main/resources/            application.yml, db/migration/
│       └── test/java/rw/ulk/iokms/    tests
├── frontend/                    React + Vite + TypeScript + Tailwind
│   └── src/
│       ├── app/                       router, providers, auth
│       ├── api/                       HTTP client, generated types
│       ├── features/                  items, review, ask, departments, ingestion, admin
│       ├── components/ui/             shadcn/ui components
│       └── lib/
├── deployment/
│   ├── docker/  compose/  nginx/  keycloak/  openldap/  backup/
├── docs/
│   ├── IOKMS Software Design Specification.pdf
│   ├── PLAN.md
│   └── adr/                           decision records
├── scripts/                     check and security-scan scripts
├── .gitignore
└── README.md
```

## 4. Code analysis and quality gates

### Static analysis

| Tool | Area | Fails the build when |
|---|---|---|
| Spotless (google-java-format) | backend | Code is not formatted |
| Checkstyle | backend | A style rule is broken |
| PMD | backend | A design or complexity rule is broken |
| SpotBugs + FindSecBugs | backend | A finding of medium severity or higher |
| ArchUnit | backend | An architecture rule is broken |
| OWASP Dependency-Check | backend | A dependency has a CVE with a score of 7 or higher |
| ESLint (typescript-eslint, react-hooks, jsx-a11y) | frontend | Any error |
| `tsc --noEmit` (strict) | frontend | Any type error |
| Prettier (+ Tailwind class sorter) | frontend | Code is not formatted |
| npm audit | frontend | A high or critical finding |
| Trivy | images, Compose | A high or critical finding |
| Gitleaks | repository | A secret is found |

### Dynamic analysis

| Tool | Area | Target |
|---|---|---|
| JUnit 5 + Testcontainers | backend | All tests pass |
| JaCoCo | backend | ≥ 80 % lines overall, ≥ 90 % in `domain` |
| PIT (mutation testing) | backend `domain` | ≥ 75 % of mutations killed |
| Vitest + coverage | frontend | ≥ 70 % lines |
| Playwright | full stack | All end-to-end flows pass |
| OWASP ZAP baseline | running stack | No high-risk alerts |
| k6 | running stack | p95 response-time target, agreed in Step 18 |
| SonarQube Community (optional, self-hosted) | all | Dashboard for all the results above |

### Commands

| Command | Runs |
|---|---|
| `mvn verify` | Formatting, Checkstyle, PMD, SpotBugs, all tests, ArchUnit, JaCoCo threshold |
| `mvn -Pquality verify` | All of the above + PIT + Dependency-Check |
| `npm run check` | ESLint, tsc, Prettier, Vitest with coverage |
| `scripts/security-scan.sh` | Trivy, Gitleaks, ZAP |

## 5. Steps

| # | Step | Area | Spec | Done when |
|---|---|---|---|---|
| 1 | Root structure, backend skeleton, quality tools, architecture rules, git | backend, docs | D1 §3, D3 §1 | `mvn verify` passes; each ArchUnit rule fails on a deliberate violation |
| 2 | Item lifecycle: `ItemState` + 5 state classes, `IllegalTransition` | backend | D2 §2, D3 §4 | Every cell of the transition table is tested; PIT ≥ 75 % |
| 3 | Types and fields: `KnowledgeType`, `FieldDefinition`, `FieldType`, field validators | backend | D2 §3 | Validator tests for each field type, required fields and allowed choices |
| 3b | Versions: `KnowledgeVersion` (number, content, field values, content hash); item gets type and owner; editing a published item starts a new draft version while the published one stays live | backend | D2 §1–2 | Version tests; the published version is unchanged while a draft exists |
| 4 | Access model: `AccessPolicy`, `Classification`, clearance, deny-by-default decision | backend | D2 §4 | Tests for all 4 decision steps |
| 5 | Trust scorer: `TrustFactor` interface, 5 factors, weights, badge | backend | D2 §5, D7 §3 | Score is always between 0 and 1; badge thresholds tested |
| 6 | Audit hash chain and verifier | backend | D5 §5 | A tampered, removed or reordered event is reported at the first break |
| 7 | Persistence: Flyway migrations (10 tables, 5 indexes), JPA adapters | backend | D5 | Testcontainers tests on PostgreSQL + pgvector |
| 8 | Use cases, REST API, error format, Keycloak security | backend | D6 | Web tests for 401/403/404/409/422/503 |
| 9 | Frontend skeleton: Vite, Tailwind, shadcn/ui, routing, login, `/api/me` page | frontend | D1 §2 | `npm run check` passes; login works against Keycloak |
| 10 | Outbox, relay, Redis job queue, dead-letter queue | backend | D5 §2 | Integration test: no job is lost on restart; repeating a job is safe |
| 11 | Frontend: item list, editor with dynamic fields, review queue | frontend | D2 §3, D6 | Component tests; the editor's checks match the backend's (422) |
| 12 | Ingestion pipeline: fetch, parse, screen, chunk, embed, index | backend | D3 §3, D7 §2 | Pipeline tests with fake ports; a retry never duplicates chunks |
| 13 | Frontend: file upload and job status | frontend | D6 | Upload returns 202; job status is shown |
| 14 | Retrieval chain (Hybrid, TrustAware, Authorized, Audited), Assistant, streaming, citation check | backend | D3 §2, D4 §1, D7 §1 | Test: hidden chunks never reach the prompt; invented citations are removed |
| 15 | Frontend: Ask page with streamed answer, sources and trust badges | frontend | D6 §2 | Component tests for the sources, token and done events |
| 16 | Nightly review job and notifications | backend | D4 §4 | Due items are flagged, re-scored and their owners notified |
| 17 | Frontend: admin pages (departments, types, audit check, analytics) | frontend | D6 | Component tests |
| 18 | Deployment: Dockerfiles, Compose per environment, Nginx, Keycloak realm, OpenLDAP seed, backup; security scans | deployment | D1 §4, D8 | Stack starts with one command; Trivy, Gitleaks and ZAP gates pass |
| 19 | End-to-end tests and load test | all | — | Playwright flows pass; k6 target met |

## 6. Decisions

| Decision | Reason |
|---|---|
| One Maven module; IOKMS modules are Java packages | Simplest form of a modular monolith; ArchUnit enforces the module boundaries |
| Base package `rw.ulk.iokms` | Project owner's choice |
| React + Vite rather than Next.js | The backend does all the work; a static single-page app behind Nginx is simpler |
| Tailwind CSS + shadcn/ui | Project owner's choice of Tailwind; shadcn/ui adds accessible components we own |
| Plain HTTP client to Ollama, no Spring AI | Fewer dependencies, full control, and easy to fake in tests |
| No calls to public AI services | Spec D8; Law No. 058/2021 |
| Shared folder instead of MinIO for files (Step 12b) | MinIO's open-source server was archived and gets no security updates (Dec 2026). A mounted folder on the file server matches the spec's "independent file server", adds no service, and is backed up with the file server. The `FileStore` port keeps an S3 store possible later |
| Tika 3.x parser modules, not the full package | Only the 7 allowed file types are parsed (PDF, DOCX, ODT, TXT, MD, HTML, CSV), so fewer libraries to patch |
| Own SSE parser instead of @microsoft/fetch-event-source (Step 15) | The package is unmaintained since 2021 and reconnects on tab focus by default, which would send a question to the model twice |
