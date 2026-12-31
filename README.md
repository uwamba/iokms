# IOKMS

On-premises knowledge management with cited AI answers.

- The design is in [docs/IOKMS Software Design Specification.pdf](docs/IOKMS%20Software%20Design%20Specification.pdf).
- The implementation plan is in [docs/PLAN.md](docs/PLAN.md).

## Layout

| Folder | Contents |
|---|---|
| `backend/` | Spring Boot application (Java 21, Maven) |
| `frontend/` | React + Vite + TypeScript + Tailwind (from Step 9) |
| `deployment/` | Docker, Compose, Nginx, Keycloak, OpenLDAP (from Step 18) |
| `docs/` | Specification, plan, decision records |
| `scripts/` | Check and security-scan scripts |

## Backend

Requirements: Java 21 and Maven 3.9.

```bash
cd backend
mvn verify               # format check, Checkstyle, PMD, SpotBugs, tests, ArchUnit, coverage
mvn spotless:apply       # format the code
mvn -Pquality verify     # also mutation tests (PIT) and dependency CVE check
mvn spring-boot:run      # start the application
```

## Frontend

Requirements: Node.js 22.22 or newer (see `frontend/.nvmrc`).

```bash
docker compose -f deployment/compose/compose.dev.yml up -d   # dev Keycloak on :8180 (alice/alice, bob/bob)
# or, without Docker (needs Java 21):  scripts/dev-keycloak.sh
cd frontend
cp .env.example .env.local
npm install
npm run dev              # http://localhost:5173, proxies /api to the backend on :8080
npm run dev:mock         # same, but /api is answered by an in-memory mock (src/mocks/)
npm run check            # ESLint, tsc, Prettier, Vitest with coverage (≥ 70 % lines)
npm run build            # production build in dist/
npm run api:types        # regenerate src/api/schema.d.ts from the running backend's OpenAPI
```

More on the frontend: [frontend/README.md](frontend/README.md) (setup, scripts, file structure, packages)
and [docs/frontend-architecture.md](docs/frontend-architecture.md) (how it works).
Every endpoint, with its status and its request and response shapes: [docs/api-contract.md](docs/api-contract.md).
