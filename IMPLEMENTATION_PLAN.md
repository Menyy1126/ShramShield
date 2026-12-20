# Implementation roadmap

**Team Menix · Winter Hacks 2026 · Plan dated 20 December 2026**  
Requirements: [PRD.md](PRD.md) · screens: [DESIGN.md](DESIGN.md) · contract: [API.md](API.md) · storage: [DATABASE.md](DATABASE.md)

Every milestone below is planned work. No implementation, test, AWS resource or deployment is claimed complete by this document. The PRD names 20 December as the delivery target but does not state the remaining hours or exact submission cutoff. Effort values are rough person-hours for sequencing, not a claim about time available.

## 1. P0 coverage map

The PRD defines exactly 18 P0 identifiers. Each has an implementation milestone and a required evidence item.

| P0 requirement | Milestone(s) | Evidence required |
|---|---|---|
| ENG-001 · Baseline gate | M1 | TEST-002: fresh packaged JAR, archive inventory, health and status assertions |
| ENG-002 · Shared API contract | M2 | TEST-003: backend and frontend fixtures agree on names, types, permissions, errors and retries |
| ENG-003 · Meaningful AWS proof | M5, M6 | TEST-004: same case, creation event and revisions readable after restart from isolated DynamoDB |
| FR-001 · Worker profile | M3, M4 | TEST-005: one profile, assigned site, valid wage, shifts and reload |
| FR-002 · Restriction evaluation | M4 | TEST-006: affected, unaffected, exempt and pending cases with order versions |
| FR-003 · Shift-based loss | M4 | TEST-007: exact paise totals, overlap, partial shift, paid and holiday exclusions |
| FR-004 · Assistance request | M5, M6 | TEST-008: same-key replay, different-key tuple conflict and one case/event |
| FR-005 · Review and support | M6 | TEST-009: review, acceptance at zero received, one verified receipt and stale-write rejection |
| FR-006 · Correction | M6 | TEST-010: immutable before/after revisions under the same case ID and retained receipt |
| FR-007 · Worker dashboard | M3, M6 | TEST-011: correct values, pending state, history, empty and unavailable states |
| FR-008 · Coordinator dashboard | M3, M6 | TEST-012: assigned-only queue, filters, detail, decisions and refresh |
| UX-001 · Mobile bilingual journey | M3, M6 | TEST-013: English/Hindi core flow, target widths, focus, zoom, touch and announced state |
| NFR-002 · Recovery | M6, M8 | TEST-014: response lost after commit, disconnect before commit and database outage |
| NFR-003 · Contention | M5, M8 | TEST-015: 100 simultaneous different-key calls yield one case and one creation event |
| NFR-004 · Atomic consistency | M5, M8 | TEST-016: transaction cancellation leaves no fragments; one of two stale competing writes wins |
| SEC-001 · Identity and ownership | M7, M8 | TEST-017: anonymous, cross-worker and unassigned-reviewer access is denied; public gate checked |
| SEC-002 · Safe input and data minimisation | M4, M7, M8 | TEST-018: invalid/forged fields rejected; logs and captures contain no prohibited data |
| SEC-003 · Audit integrity | M5, M8 | TEST-019: one immutable event per committed action; replay does not duplicate business effects |

## 2. Critical path and parallel work

1. **M1 baseline recovery is the start gate.** Do not implement feature work until a fresh artifact contains the status controller and passes its health/status checks.
2. **M2 locks the contract.** Mensi owns the end-to-end implementation against the exact `API.md` fields and fixture values, preserving prior contributions and checking shared-contract implications.
3. **Single end-to-end owner after M2:** Mensi implements the client and backend together, with business engines and persistence boundaries kept independently testable. Cognito configuration and authorization review start during M1/M2; public route exposure stays blocked until M7 passes.
4. **M6 integrates the same records end to end.** Pair on first submission, reviewer receipt and correction. Use one isolated AWS table and one synthetic case fixture.
5. **M8 verifies the release gates.** Stop for unresolved correctness, duplicate, ownership, audit or transaction failures. Never replace a failing AWS proof with a local fixture claim.
6. M9 hosted delivery is conditional on the exact Boot 4.2.1 Lambda adapter gate, Cognito checks, AWS access and a cost cap. M10 records only evidence produced by the demonstrated revision.

If available time is short, protect the baseline, shared contract, exact calculation, case transaction, reviewer receipt, correction, owner checks and genuine database evidence. Defer P1/P2 work and hosting before cutting reliability or security checks. The minimum safe fallback is an isolated local UI/backend using real synthetic DynamoDB writes and loopback-only synthetic principals. If DynamoDB is unavailable, label the rehearsal fixture-backed and mark ENG-003 blocked.

## 3. Milestones

### MILESTONE 1 — Backend Baseline Recovery

**Goal:** pass PRD ENG-001 before feature work. **Owner:** Mensi. **Estimate:** 3 person-hours. **Dependencies:** Java 21 and Maven Wrapper. **Requirement:** ENG-001.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M1-1 · Fresh package and artifact inspection | `backend/pom.xml`, wrapper configuration, `backend/target/` generated output | Run a fresh wrapper verification/package build. Inspect the new archive and verify it contains `BackendApplication` and `SystemController`. Do not use the existing stale ignored JAR. Save command/output evidence. |
| M1-2 · Prove preserved endpoints | `backend/src/main/java/com/menix/backend/controller/SystemController.java`, `backend/src/main/resources/application.yaml`, baseline tests | Start that exact artifact on port 8081. Require `GET /actuator/health` → HTTP 200 with `UP` and no details; require `GET /api/v1/system/status` → HTTP 200 with ShramShield, Menix, `RUNNING` and build version. |
| M1-3 · Resolve version and add regression coverage | `backend/pom.xml`, `SystemController.java`, `backend/src/test/java/com/menix/backend/` | Source `version` from build metadata and add endpoint assertions. M1 is incomplete until the new packaged JAR passes both route checks. Test evidence: TEST-002. |

**Completion checklist:**

- [ ] Fresh build succeeds from the wrapper.
- [ ] Archive contains the controller and the new build version.
- [ ] Health and system status pass against the packaged artifact on 8081.
- [ ] Regression test and exact command are recorded; no stale JAR is used.

### MILESTONE 2 — Shared API Contract

**Goal:** make all application surfaces implement the same wire contract. **Owner:** Mensi. Existing teammate contributions remain preserved. **Estimate:** 2 person-hours. **Dependencies:** M1. **Requirement:** ENG-002.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M2-1 · Freeze field and permission contract | `API.md`, `DATABASE.md`, `DESIGN.md` only through shared review | Confirm field spelling, integer paise, lifecycle codes, role scopes, ETags, idempotency, duplicate response, `null` pending loss and common errors. Confirm programme `P001`, period `DEC2026`, worker `W001` and case `REQ-001`. |
| M2-2 · Share copy-ready fixtures | Planned `frontend/src/tests/fixtures/` and backend test resources under `backend/src/test/resources/` | Copy original and corrected calculations plus duplicate, pending, exempt, partial, stale, declined and wage-correction cases without renaming fields. Verify the original and corrected revisions point to the same case. TEST-003. |

**Completion checklist:**

- [ ] Mensi verifies contract and fixture IDs across the application.
- [ ] No total, role or worker ID is client-authoritative.
- [ ] Frontend and backend examples are byte-for-byte equivalent for shared payloads.

### MILESTONE 3 — Frontend Foundation

**Goal:** build the P0 shell and worker/coordinator navigation. **Owner:** Mensi. Preserve existing frontend contributions. **Estimate:** 6 person-hours. **Dependencies:** M1 and M2. **Requirements:** FR-007, FR-008, UX-001.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M3-1 · Initialise React JavaScript app | `frontend/package.json`, Vite config, `frontend/src/` | Use JavaScript/JSX, Vite and Tailwind. Pin compatible dependencies. Add React Router and page shells for W01–W07 and N01–N04 without enabling unsupported actions. |
| M3-2 · Add API client and shared components | `frontend/src/services/apiClient.js`, `frontend/src/components/`, `frontend/src/app/` | One Axios client handles auth, JSON, request IDs and common safe errors. Add reusable navigation, labelled input, loading, empty, pending, error, conflict and confirmation components. No client calculation of money. |
| M3-3 · Core English/Hindi labels and responsive states | `frontend/src/locales/`, styles and feature pages | Cover all P0 labels, validation, status, decision and recovery messages. Match 360, 768 and 1280 CSS px; maintain 44 px targets, focus and 200% zoom. Preserve draft and selected case when changing language. |
| M3-4 · Fixture-driven UI checks | `frontend/src/**/*.test.jsx` | Build Vitest tests around the API fixtures, not hand-coded success data. Cover status, empty, pending, duplicate and unavailable display. TEST-011, TEST-012, TEST-013. |

**Completion checklist:**

- [ ] Routes and navigation match DESIGN.md.
- [ ] Fixture views are visibly marked synthetic until API calls are connected.
- [ ] No charts or optional P2 pages block the core journey.

### MILESTONE 4 — Core Business Logic

**Goal:** implement explainable profile, restriction and loss rules. **Owner:** Mensi. **Estimate:** 8 person-hours. **Dependencies:** M1 and M2; can run alongside M3. **Requirements:** FR-001, FR-002, FR-003, SEC-002.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M4-1 · Worker, worksite and shift models/services | `backend/src/main/java/com/menix/backend/model/`, `service/`, `dto/`, `enums/` | Bind one profile to one authenticated subject. Validate assigned site, dates, occupation, language, positive daily wage and shift pay allocations. Keep a stable shift ID, schedule, breaks, holiday, cancellation and evidence versions. |
| M4-2 · RestrictionEngine | `engine/`, restriction/order models and service tests | Match verified zone, activity, category, interval and order version. Return affected, unaffected, exempt or pending with source and reason. Merge overlapping orders; use half-open intervals. AQI alone never classifies work. |
| M4-3 · IncomeLossEngine | `engine/`, calculation DTO/model and tests | Count one current verified revision per shift. Intersect working, cancelled and restriction intervals; exclude breaks, paid work, holidays and unrelated absences. Use integer paise and half-up rounding once per shift. Pending loss remains null. |
| M4-4 · Validate correction proposals without publishing them | correction DTO/model and `CorrectionService` | Reject unknown fields, invalid wage/amount/range, changed evidence versions and more than one pending case correction. Return a proposal, never accept a client-supplied total. TEST-005–007 and TEST-018. |

**Completion checklist:**

- [ ] Unit fixtures cover all four restriction outcomes.
- [ ] Overlapping restrictions count a minute once.
- [ ] Full and partial pay, paid shifts, zero loss and pending evidence have distinct results.
- [ ] Ramesh's original verified estimate equals 1,200,000 paise.

### MILESTONE 5 — DynamoDB Integration

**Goal:** prove key reads/writes early, then implement durable case integrity. **Owner:** Mensi. **Estimate:** 8 person-hours. **Dependencies:** M2, access to an authorised isolated DynamoDB table; begin the account/permission check as early as M1. **Requirements:** ENG-003, FR-004, NFR-003, NFR-004, SEC-003.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M5-1 · Early AWS SDK v2 read/write spike | `backend/pom.xml`, `config/`, `repository/`, planned `infrastructure/` SAM config | Verify scoped credentials, region and table access with synthetic rows before building workflow dependencies. Use a short-lived test operation and record table/region evidence. Do not create resources without owner/cost approval. |
| M5-2 · Implement table keys and repositories | `repository/`, `model/`, `config/`, `DATABASE.md` if reviewed schema changes occur | Implement direct/Query access for profile, programme, shifts, impact, case, event, correction and receipt. Add sparse reviewer GSI query. No interactive scans. Keep AWS SDK types in repository/config. |
| M5-3 · Conditional case and receipt writes | `AssistanceService`, repositories and repository integration tests | In one transaction create tuple claim, case v1, one creation event and idempotency record. One unique provider-reference guard and receipt transaction protects confirmed totals. Same tuple always resolves to one case, including a closed case. |
| M5-4 · Optimistic writes and atomic audit | review/correction repository commands, audit event model and tests | Check ownership and active binding, case/correction/evidence versions and expected state in the actual conditional write. Any failed transaction leaves no case, receipt, revision or event fragment. TEST-004, TEST-008, TEST-015, TEST-016 and TEST-019. |

**Completion checklist:**

- [ ] Seed is synthetic and repeatable only when existing values match.
- [ ] Claim is permanent; no TTL used for business uniqueness.
- [ ] A 100-client contention test has exactly one case and creation event.
- [ ] Transaction cancellation and lost-response recovery are demonstrated from base items.

### MILESTONE 6 — End-to-End Assistance Workflow

**Goal:** connect worker, reviewer, receipt and correction using one persistent case. **Owner:** Mensi. Preserve existing frontend contributions. **Estimate:** 8 person-hours. **Dependencies:** M2, M4, M5 and M7 local authentication boundary. **Requirements:** FR-004–FR-008, NFR-002, UX-001.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M6-1 · Worker impact, selection and submission | `backend/controller/`, services and DTOs; `frontend/src/features/worker/`, API client | Worker selects a server-returned programme/period, reviews the estimate, submits once and gets a case ID. Duplicate or uncertain results route to the same case. Do not show a second create action when a tuple claim exists. |
| M6-2 · Coordinator queue and review | reviewer controller/service; `frontend/src/features/review/` | Queue is server-scoped. Reviewer starts review and accepts using expected version. Acceptance leaves `confirmedSupportPaise` at zero. Stale action returns 409, keeps draft reason and requires reload/reconfirm. |
| M6-3 · Confirm receipt and track case | receipt endpoint/service; W05, N02 and N03 pages | Coordinator records a unique confirmed simulated receipt. UI then shows receipt and recomputed gap from the same snapshot. Duplicate provider reference never adds money. |
| M6-4 · Verify correction and explain revision | correction endpoint/service; W06, N04 and W07 pages | Verify S14/S15 as paid in one transaction. Original case remains `REQ-001`; revision 1 remains unchanged; revision 2 is 13 shifts, 1,040,000 loss, 500,000 confirmed and 540,000 gap. TEST-009–012 and TEST-014. |

**Completion checklist:**

- [ ] One current case ID is visible from submit through correction.
- [ ] Network retry does not create another request or event.
- [ ] Acceptance and receipt have different timeline entries and amounts.
- [ ] Correction shows before/after evidence and calculation revisions.

### MILESTONE 7 — Authentication and Security

**Goal:** validate identity and scope before any public protected route. **Owner:** Mensi end to end. Preserve existing teammate contributions. **Estimate:** 6 person-hours. **Dependencies:** begin design/configuration during M1/M2; public verification needs the contract and deployed identity settings. **Requirements:** SEC-001 and SEC-002.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M7-1 · Configure Cognito sign-in and recovery | `frontend/src/features/auth/`, locale files, `infrastructure/` | Use managed sign-in with authorization code + PKCE, configured callback URLs and pre-provisioned synthetic accounts. Determine allowed identifier, email/code recovery and administrator MFA from actual Cognito configuration. No browser client secret or privilege selector. |
| M7-2 · Validate access token and server-owned binding | `backend/security/`, `config/`, role-binding repository and test setup | Validate signature, issuer, audience/client binding, expiry, access-token use and required scopes. Resolve actor and role server-side. Check ownership/assignment on reads, lists, history, replay and writes. Deny by default. |
| M7-3 · Prove private-route failure behaviour | backend security/integration tests; frontend sign-in/expired/access-denied states | Test absent, expired, wrong-scope, wrong-owner and unassigned-reviewer requests. Unknown and other-worker IDs return the same safe 404. Synthetic fixed principals only on loopback and rejected in hosted configuration. TEST-017/018. |

**Completion checklist:**

- [ ] Anonymous and cross-worker calls expose no resource data.
- [ ] Session expiry clears private UI state and does not silently replay writes.
- [ ] Public access remains disabled until all hosted checks pass.
- [ ] Account recovery UI matches the configured Cognito recovery path and does not reveal account existence.

### MILESTONE 8 — Testing

**Goal:** produce evidence for all core correctness and safety claims. **Owner:** Mensi end to end. Preserve prior frontend test contributions. **Estimate:** 8 person-hours. **Dependencies:** M3–M7. **Requirements:** NFR-002–004 and SEC-001–003.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M8-1 · Backend unit and controller coverage | `backend/src/test/java/` | JUnit/Mockito checks calculation arithmetic, overlapping order windows, field validation, state transitions, error mapping and authorized responses. All P0 calculation cases pass. |
| M8-2 · Isolated persistence and failure tests | backend repository/integration tests and test fixtures | Inject cancellation, lost response, pre-commit disconnect and temporary DB failure; replay same key. Race 100 creates and two reviewer updates. Read back authoritative case, receipt, event and revisions. TEST-014–016, TEST-019. |
| M8-3 · Vitest and responsive browser checks | `frontend/src/**/*.test.jsx`, manual evidence notes | Cover worker/reviewer journeys, exact shared fixtures, pending/duplicate/stale/unauthorized/unavailable states, English/Hindi, keyboard, 360/768/1280 widths, touch targets and 200% zoom. |
| M8-4 · Security and evidence review | test report and redacted evidence under an approved location | Inspect logs, client bundle, errors, screenshots and API responses for private data/credentials. Record every test as pass/fail/blocked/not run with commit and environment. TEST-017–019. |

**Completion checklist:**

- [ ] No acceptance criterion is marked pass from a mock alone where persistence is required.
- [ ] Every failed or blocked P0 test remains visible in the report.
- [ ] No benchmark, accessibility result or hosted claim is made without actual evidence.

### MILESTONE 9 — Deployment

**Goal:** deploy only after security and Lambda compatibility gates pass. **Owner:** Mensi end to end for SAM/API Gateway/backend/DynamoDB/CloudWatch and frontend hosting. **Estimate:** 6 person-hours. **Dependencies:** M1, M5, M7, M8 and cost approval. **Priority:** P1 delivery; P0 AWS database proof can run from the isolated local application.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M9-1 · Package and test Spring Boot 4 Lambda adapter | `backend/pom.xml`, planned Lambda handler, `infrastructure/template.yaml` | Pin a published Boot 4 adapter only after verifying Boot 4.2.1 dependency compatibility. Use HTTP API payload v2.0 and `RequestStreamHandler`. Test the exact deployment artifact locally with SAM. If it fails, block Lambda deployment; do not use the Boot 3 adapter. |
| M9-2 · Define least-privilege SAM resources | `infrastructure/template.yaml`, parameter/config documentation | Define API Gateway, Lambda Java 21, one environment table, scoped runtime role, log groups and retention. Validate access and costs before deploy. Keep stage and data isolated. |
| M9-3 · Host and automate gated builds | `.github/workflows/`, Amplify configuration, frontend environment docs | GitHub Actions runs Maven verification, Vitest and Vite build. Deployment requires passing checks and explicit environment approval. Amplify calls the configured API origin; no secrets in client variables. |
| M9-4 · Verify hosted route and monitoring | deployment evidence/report | Confirm HTTPS, Cognito access/denial, health, CloudWatch correlation and one controlled recovery. Record deployed revision, region and observation window. No public protected route before this checklist passes. |

**Completion checklist:**

- [ ] Exact Boot 4.2.1 handler package works before publishing SAM resources.
- [ ] Cognito and server authorization are enabled and verified.
- [ ] IAM, retention, region and cost cap reviewed.
- [ ] No feature is labelled deployed unless reachable and verified in the stated environment.

### MILESTONE 10 — Submission

**Goal:** present the verified product and honest evidence. **Owner:** Mensi, preserving teammate contributions. **Estimate:** 3 person-hours. **Dependencies:** M1 and the highest completed product gate. **Requirements:** PRD section 14 and the P0 gates shown in the coverage map; ENG-004 and SEC-004 apply when hosted delivery is claimed.

| Task | Files affected | Acceptance and test requirement |
|---|---|---|
| M10-1 · Review README and diagrams | `README.md`, `ARCHITECTURE.md`, `DATABASE.md`, `API.md` after shared review | README describes actual running setup and limitations; architecture diagram matches the deployed or isolated topology. Existing requirements/design documents remain authoritative. |
| M10-2 · Collect evidence and disclosure | approved submission material, test report, redacted screenshots | Use test output and AWS records from the exact demo revision. Include synthetic-data statement, AWS evidence only if it is real, and required AI tool disclosure. Remove identifiers, tokens and account details. |
| M10-3 · Rehearse final walkthrough | demo recording and final repository review notes | Keep video under three minutes (PRD target 2:50). Show duplicate recovery, stale review, accepted-with-zero receipt, confirmed receipt, same-case correction, access denial and only test results actually achieved. |

**Completion checklist:**

- [ ] Confirm organiser cutoff, timezone, branch and submission format before recording.
- [ ] Inspect `git status`, final diff and the exact revision used by the demo.
- [ ] Label any blocked integration and fixture-backed rehearsal accurately.

## 4. Fallback plan

| Delay | Safe fallback | What remains blocked |
|---|---|---|
| AWS deployment or Lambda adapter | Run the packaged Spring application on loopback and use the isolated real DynamoDB table for case proof. Verify transactions and persistence directly. | Hosted Lambda claim. If no isolated AWS table is accessible, ENG-003 is blocked and fixtures must be labelled local. |
| Cognito setup | Use server-configured synthetic principals only on loopback with the same service ownership checks. Keep all protected routes private. | Any public link, hosted private data or hosted write route. |
| Programme/source provider or other external service | Use prepared catalogue, order and evidence records marked `SIM-`; keep interfaces pointed at the agreed contract. | Claim of live official source or external partner integration. |
| Frontend/backend integration | Keep the UI on the exact shared API fixtures and label it demo-only. Pair on the smallest end-to-end submission path next. | Claim that a fixture response is persisted or live. |
| Available time below estimates | Cut P2 work, optional charts, broad administration and hosting before correctness, audit, authorization, idempotency or receipt checks. Complete one vertical synthetic case path. | Any omitted P0 remains incomplete; report the gap rather than changing priority silently. |

## 5. Immediate next coding task

Start M1-1: run a fresh Maven Wrapper build, inspect the newly produced executable JAR for `SystemController`, then start that artifact and verify both preserved HTTP endpoints. M1-2 and M1-3 must close the version mismatch and add regression coverage before business feature work begins. No application source was changed as part of this planning task.
