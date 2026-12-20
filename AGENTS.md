# ShramShield agent and contributor rules

These rules apply to coding agents and human contributors. The project is a Java 21 / Spring Boot 4.2.1 modular monolith with a React JavaScript frontend. Read the source documents before changing code.

## 1. Read first and preserve work

1. Read `PRD.md`, `DESIGN.md`, `ARCHITECTURE.md`, `DATABASE.md`, `API.md` and the relevant portion of `IMPLEMENTATION_PLAN.md` before implementation. Inspect the files you intend to change, nearby tests and the current `git status --short --branch`.
2. Treat the PRD as the authority for behaviour and priorities, DESIGN as the screen and interaction contract, API as the client/server wire contract, and DATABASE as the persistence and transaction contract. Resolve conflicts with the owners and update all affected documents before changing the implementation.
3. Preserve working code, ignored local evidence and all uncommitted teammate edits. Do not reset, clean, stash, checkout over, or rewrite another person's work. Do not edit a shared file while its owner has an active uncommitted change; coordinate a handoff first.
4. Do not infer that a listed, planned or mocked feature exists. Check the current tree and verify the implementation before reporting it as working.

## 2. Team ownership and Git

| Owner | Primary paths and work |
|---|---|
| Mensi Borad | End-to-end implementation and integration across `frontend/`, `backend/` and `infrastructure/`, including React, Java business logic, data access, testing and deployment configuration. |
| Damini Talaviya | Existing frontend and other teammate contributions remain preserved. No path is assigned exclusively to Damini for the current implementation. |
| Shared history | Preserve prior API, design, documentation and teammate work. Mensi owns current end-to-end changes; coordinate before editing any path with active teammate work. |

- `main` is the reviewed release branch; `develop` is integration. Mensi owns the current end-to-end work on `feature/mensi-backend`, including frontend paths. Preserve existing teammate commits and contributions. Never force-push, amend or rewrite a teammate's published commit.
- Keep changes scoped to Mensi's end-to-end ownership and the user-requested milestone. Preserve teammate work and coordinate before touching any path with an active edit.
- Before a commit, inspect the staged diff and status. Stage only intended files. Never commit credentials, tokens, private keys, real worker information, `target/`, `node_modules/`, generated bundles, or local environment files.

## 3. Java and backend design

- Keep the backend in `com.menix.backend`, Java 21 and the configured Spring Boot 4.2.1 line. Use the Maven Wrapper and the current Spring starters. Do not downgrade Spring Boot to satisfy an adapter.
- Follow existing Java style: `UpperCamelCase` types, `lowerCamelCase` methods/fields, `UPPER_SNAKE_CASE` enum constants, specific domain names and constructor injection. Prefer immutable request/response records where they fit.
- Keep controllers thin: bind HTTP, validate DTOs and map results. Services own use cases, authorisation, state transitions and transaction composition. Engines remain deterministic and side-effect free. Repositories own DynamoDB keys and SDK calls.
- Reuse a concrete service or value type when it already expresses the need. Add interfaces, factories, base classes or generic helpers only for a real boundary or a second implementation.
- Add Bean Validation to request DTOs and domain checks for ownership, cross-field rules, dates, versions, integer paise ranges and allowed state transitions. Reject unknown write fields and never trust client roles, identities, totals or receipt sums.
- Use the shared error codes and body in `API.md`. Return the same safe 404 for unknown and out-of-scope record IDs. Never return stack traces or raw AWS exceptions.

## 4. React conventions

- Use React with JavaScript and JSX, Vite, Tailwind CSS, Axios, React Router, Lucide React, Recharts only for a justified later aggregate view, i18next and Vitest. Do not add TypeScript, a second backend framework, a competing UI framework or a state library without an agreed need.
- Keep one Axios client and the exact API field names from `API.md`. Financial truth, permissions and eligibility come from the server. Do not calculate a replacement estimate or make a fixture look like a live response.
- Use reusable, accessible components from `DESIGN.md`. Keep page drafts and filters local to the signed-in identity. Handle loading, empty, pending, offline, conflict and uncertain-write states explicitly. Translate all P0 user-facing copy into English and Hindi.
- Do not retry a stale or denied write. For an uncertain write, retain the original key and exact payload in the current intent and check the case before allowing another submission.

## 5. Security and configuration

- Deny protected access by default. Validate Cognito access tokens server-side and resolve role, ownership, reviewer assignment, site, programme and organisation from server-managed bindings on every request.
- Public protected APIs require Cognito, HTTPS and verified authorisation. A fixed synthetic principal is allowed only in an isolated loopback development setup, disabled by default and rejected in hosted configuration. Never accept a role picker or identity header from the browser.
- Store secrets in managed local/host configuration, never in Git, the Vite bundle, fixtures, screenshots or logs. Use least-privilege runtime IAM and temporary credentials. Do not log tokens, idempotency keys, request bodies, free-text reasons, names, wages or support amounts.
- Keep demo data synthetic and label it. Do not collect Aadhaar, bank details, medical information, identity documents or real worker records. User-entered reason text is capped at 500 characters and must not contain personal identifiers.
- Keep `GET /actuator/health` minimal. Do not expose actuator details, debug endpoints, table contents or credential values.

## 6. Persistence and reliability

- Follow the single-table access patterns and exact transaction boundaries in `DATABASE.md`. Do not add scans to an interactive path or create one table per entity without a measured requirement.
- Persist money as integer paise. Preserve immutable evidence and calculation revisions. One `(workerId, programId, periodId)` tuple has one permanent case claim; one shift is counted once; one provider receipt reference is credited once.
- Use conditional writes, durable idempotency records, DynamoDB transactions and expected versions. Do not use JVM locks or frontend disabled buttons as concurrency control. A stale reviewer write must return `409` and must not create a business event.
- Keep assistance acceptance distinct from a verified receipt. Store pending shift loss as unknown (`null`) rather than zero. Never rewrite an earlier calculation during correction.
- Do not use DynamoDB TTL as an exact business deadline. Retain case claims, evidence, receipts, operations and audit history for the case lifetime.

## 7. Dependencies, tests and documentation

- Reuse the dependencies already present. Before adding a dependency, show the specific need, confirm Java 21 / Spring Boot 4.2.1 compatibility, inspect maintenance and transitive risk, and update the relevant build owner. Do not add packages just to advertise a stack component.
- Add JUnit tests for business boundaries, validation and state transitions; Mockito tests for service orchestration; and integration tests for repository conditions and API mapping. Use Vitest for frontend behaviour. Do not substitute mocks for the isolated DynamoDB concurrency proof.
- For persistence changes, test duplicate keys, transactions, rollback, stale versions, retries and cross-owner access. For calculation changes, include independently calculated paise fixtures, overlapping orders, partial cancellations and pending evidence. For UI changes, cover loading, failure, keyboard access and both core languages.
- Run the relevant tests and then the project verification command for the changed area. Report the exact command and pass/fail/blocked/not-run result. Never say tests passed if they were not run, and never call a fixture an AWS integration.
- Update `API.md` for wire changes, `DATABASE.md` for key or transaction changes, `ARCHITECTURE.md` for component or deployment changes, and `PRD.md`/`DESIGN.md` only through owner review. Keep acceptance evidence linked to requirement IDs.

## 8. Incomplete work and AWS cost

- Mark unfinished routes, feature flags and deployment integrations clearly. Hide unsupported UI actions and reject unsupported server actions. A stub, local fixture or successful compilation does not prove a feature works.
- Use an isolated table, on-demand capacity, small projections, bounded pages and finite CloudWatch log retention for the demo. Do not create optional AWS services, run broad load tests or leave temporary resources without an approved cost and owner. Record the environment and region for AWS evidence.
- Before deployment, verify the Spring Boot 4 Lambda handler and artifact against the actual dependency set. The Boot 3 Lambda adapter is not compatible by assumption. If a public auth or Lambda gate has not passed, keep the demonstration isolated and label the blocked gate accurately.
- Finish reports must distinguish implemented, tested, deployed and demonstrated. State limitations and unresolved blockers plainly. Do not claim a partnership, payment, eligibility decision, AWS deployment or successful test without evidence.
