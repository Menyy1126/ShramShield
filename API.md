# REST API contract

**Contract v1 · Team Menix · 20 December 2026**
[Product rules](PRD.md) · [Screen behaviour](DESIGN.md) · [Data model](DATABASE.md) · [Architecture](ARCHITECTURE.md)

This is the shared implementation contract for the React client and Spring MVC backend. The six case detail, history, worker-list, reviewer-queue, review and receipt routes (API-08–13) are implemented and covered by loopback demo tests. Case operations use the process-local demo adapter only; hosted authentication and durable DynamoDB writes remain unimplemented. A compiled route or fixture is not deployment or AWS evidence.

PRD ENG-002 and DESIGN section 16 contain earlier candidate route spellings. Their product and screen rules remain authoritative; this file finalises the v1 route names from the requested endpoint list. The mapping is deliberate: `/workers/me` becomes `/me`; `/workers/me/impact` becomes `/me/impact`; `POST /workers` becomes authenticated `POST /me`; the general case list becomes the assigned-only `/reviewer/requests`; case transitions become `PATCH /assistance-requests/{id}/review`; and `/support` becomes `/receipts`. Worker correction reports use `/me/corrections`, while decisions use `/corrections/{id}/review`. The earlier `GET /sites/{siteId}/impact` is deferred with the P2 contractor workspace; P0 site reasons are available through scoped shifts, impact and restriction reads.

## 1. Scope and conventions

Base path: `/api/v1`. JSON uses UTF-8. Successful responses return the resource object directly, except paginated lists, which use `{ "items": [], "nextCursor": null }`. Errors use the common shape in section 3. Do not add a success envelope.

| Convention | Rule |
|---|---|
| Identity | Hosted protected calls send a Cognito **access token** as `Authorization: Bearer <token>`. Resolve subject, role and scope from verified token claims plus the server-managed binding. Never accept a role, `workerId`, reviewer ID or ownership from the client. |
| Roles | `WORKER`, `CONTRACTOR`, `COORDINATOR`, `ADMIN`. Route role lists are an upper bound; services also check ownership, organisation, assignment and action on every call. |
| IDs | Opaque strings. Fixture values such as `W001`, `REQ-001` and `COR-001` are synthetic. |
| Time | RFC 3339 timestamp with offset, for example `2026-12-14T08:00:00+05:30`. Dates are `YYYY-MM-DD` in `Asia/Kolkata`. Period IDs are canonical catalogue IDs, not client-computed date ranges. |
| Money | JSON integer paise, nonnegative unless a signed delta is explicitly named. `80000` means INR 800. Use checked integer arithmetic; never send decimal rupees or accept a client-computed total. Currency is INR. |
| Empty vs unknown | `0` means verified zero. `null` means unknown or pending. Omit an optional field only when the contract says it is optional. |
| Versions | Mutable resource responses include their version and an `ETag`. Updates send that exact ETag in `If-Match`; a mismatch is `409 STALE_VERSION`. Case ETags are formatted as `"case-<caseVersion>"`; profile and correction ETags use their respective version. |
| Writes | Every POST or PATCH sends a unique, opaque `Idempotency-Key` for that actor and intent. Keep the exact key and payload together until the result is known. Same key and same fingerprint replays the original result; same key with a changed method, path, body or expected version returns `409 IDEMPOTENCY_CONFLICT`. Never log the key. |
| Pagination | `limit` defaults to 20 and is capped at 50. `cursor` is opaque and bound to the authenticated subject, route and filters. Clients do not construct cursors. |
| PII | Only synthetic values in the demo. Do not send Aadhaar, bank details, documents, medical information or personal identifiers in free text. |

### Existing routes

| Method and URL | Auth | Current source contract | Planned response |
|---|---|---|---|
| `GET /api/v1/system/status` | Public, minimal operational metadata | `SystemController` returns `application`, `team`, `status`, `version`, `message`; currently hardcodes version `1.0.0`. | Preserve all fields and values, with `version` sourced from Maven build metadata after ENG-001. |
| `GET /actuator/health` | Public, health only | Actuator is configured and health details are hidden. | `200 {"status":"UP"}` when healthy. Do not expose details. |

These routes are not evidence of a successful packaged runtime. The existing ignored JAR was found without `SystemController.class`.

## 2. Endpoint inventory

There are **20 proposed business endpoints**: 17 for the P0 path and three deferred P2 administration endpoints. `POST /api/v1/me` is included because FR-001 requires first-time profile registration; the provided endpoint list did not include a create operation. The two existing routes above are preserved separately.

| ID | Method and URL | Roles | Priority and screen |
|---|---|---|---|
| API-01 | `GET /api/v1/me` | WORKER | P0 · W01 Profile |
| API-02 | `PATCH /api/v1/me` | WORKER | P0 · W01 Profile |
| API-20 | `POST /api/v1/me` | WORKER | P0 · W01 Registration (required by FR-001) |
| API-03 | `GET /api/v1/me/impact` | WORKER | P0 · W02 Home, W03 My shifts |
| API-04 | `GET /api/v1/me/shifts` | WORKER | P0 · W03 My shifts |
| API-05 | `POST /api/v1/me/corrections` | WORKER | P0 · W06 Report a mistake |
| API-06 | `GET /api/v1/assistance-programmes` | WORKER | P0 · W04 Programme selection |
| API-07 | `POST /api/v1/assistance-requests` | WORKER | P0 · W04 Request support |
| API-08 | `GET /api/v1/assistance-requests/{id}` | Owner or assigned COORDINATOR | P0 · W05 / N02 Case detail |
| API-09 | `GET /api/v1/assistance-requests/{id}/history` | Owner or assigned COORDINATOR | P0 · W05 / N02 Timeline |
| API-10 | `GET /api/v1/me/assistance-requests` | WORKER | P0 · W05 My request and recovery |
| API-11 | `GET /api/v1/reviewer/requests` | COORDINATOR | P0 · N01 Assigned cases |
| API-12 | `PATCH /api/v1/assistance-requests/{id}/review` | Assigned COORDINATOR | P0 · N02 Review |
| API-13 | `POST /api/v1/assistance-requests/{id}/receipts` | Assigned COORDINATOR | P0 · N03 Confirmed receipt |
| API-14 | `GET /api/v1/restrictions` | Worker or assigned site/org actor; ADMIN | P0 read · W03 order detail |
| API-15 | `POST /api/v1/restrictions` | ADMIN | P2 deferred · D01 Restriction editor |
| API-16 | `POST /api/v1/restrictions/{id}/publish` | ADMIN | P2 deferred · D01 Publish confirmation |
| API-17 | `GET /api/v1/corrections/{id}` | Owner or assigned COORDINATOR | P0 · W06 / N04 Correction detail |
| API-18 | `PATCH /api/v1/corrections/{id}/review` | Assigned COORDINATOR other than reporter | P0 · N04 Review correction |
| API-19 | `GET /api/v1/analytics/impact` | ADMIN | P2 deferred · D01 Impact summary |

`POST /restrictions`, `POST /restrictions/{id}/publish` and `/analytics/impact` are deferred because PRD FR-009 is P2. P0 uses prepared, verified synthetic orders and shows applicable source/reason data through the worker impact and shifts responses. The GET restriction route is a scoped read used to inspect that evidence. No additional contractor workspace routes are introduced because FR-011 is P2.

The route descriptions in sections 4–8 contain the copy-ready body/response examples. This matrix makes path/query inputs, headers, validation, response codes, retry/concurrency rules and frontend mapping explicit for every proposed endpoint. Shared `429 RATE_LIMITED` and `500 INTERNAL_ERROR` may apply to any route in addition to the listed domain errors.

| ID | Path params · query · body | Headers | Validation and success / errors | Idempotency and concurrency | Frontend component |
|---|---|---|---|---|---|
| API-01 | None · none · none | Bearer, Accept | Bound worker profile exists; 200; 401/403/404/503 | Read-only; return one profile version | W01 Profile |
| API-02 | None · none · `preferredLanguage`, `skillCodes` | Bearer, JSON, Idempotency-Key, `If-Match` | Only permitted preference fields, supported language/skills; 200; 400/401/403/404/409/503 | Same key replays; profile ETag allows one winner | W01 Profile |
| API-03 | None · required `programId`, `periodId` · none | Bearer, Accept | Pair is canonical and in worker scope; 200; 400/401/403/404/503 | Read-only coherent snapshot; never mutate calculation on GET | W02 Home, W03 My shifts |
| API-04 | None · required pair, optional status/limit/cursor · none | Bearer, Accept | Status enum and scoped opaque cursor; 200; 400/401/403/404/503 | Read-only; cursor binds subject and filters; line loss may be null | W03 My shifts |
| API-05 | None · none · case/pair/reason/changes | Bearer, JSON, Idempotency-Key, case `If-Match` | Own case; 1–15 unique current shifts; reason 1–500 chars; 201; 400/401/403/404/409/503 | Same-key replay; case/evidence conditions permit one pending correction | W06 Report a mistake |
| API-06 | None · optional `periodId` · none | Bearer, Accept | Return active assigned catalogue options; 200; 400/401/403/503 | Read-only; create route rechecks active programme/window | W04 Programme selection |
| API-07 | None · none · `programId`, `periodId`, `calculationRevision` | Bearer, JSON, Idempotency-Key | Positive current verified estimate and open canonical pair; 201 new / 200 existing or replay; 400/401/403/404/409/503 | Durable tuple claim and transaction; every race resolves to one case ID | W04 Request support |
| API-08 | `{id}` case ID · none · none | Bearer, Accept | Owner or assigned coordinator; 200; 401/403/404/503 | Read-only authoritative base read; same 404 for unknown/out-of-scope | W05 My request, N02 Case detail |
| API-09 | `{id}` case ID · optional limit/cursor · none | Bearer, Accept | Owner or assigned coordinator; 200; 400/401/403/404/503 | Read-only immutable event query; page bound to authorised case | W05 Timeline, N02 History, W07 Comparison |
| API-10 | None · optional complete pair, status/limit/cursor · none | Bearer, Accept | Pair filters supplied together; own tuple claims only; 200; 400/401/403/503 | Read-only durable recovery across sessions; no client key is needed to find an existing tuple | W05 Recovery |
| API-11 | None · required period, optional status/limit/cursor or exact case ID · none | Bearer, Accept | Coordinator assignment applied before rows/counts; 200; 400/401/403/429/503 | Read-only GSI page is eventually consistent; detail reload required before action | N01 Assigned cases |
| API-12 | `{id}` case ID · none · action/reason/evidenceRef | Bearer, JSON, Idempotency-Key, case `If-Match` | Assigned coordinator; valid current-state action; 200; 400/401/403/404/409/503 | Same key replays; conditional case version rejects stale reviewers | N02 Review, W05 Timeline |
| API-13 | `{id}` case ID · none · provider/reference/amount/date/evidenceRef | Bearer, JSON, Idempotency-Key, case `If-Match` | Accepted/open-supported case, positive integer paise and verified evidence; 201; 400/401/403/404/409/503 | Transaction + provider/reference guard + case ETag; no duplicate credit | N03 Record receipt, W05 Receipt |
| API-14 | None · required `siteId`, `periodId` · none | Bearer, Accept | Caller assigned to site/org; 200; 400/401/403/404/503 | Read-only versioned order result; never changes published revision | W03 Order detail; D01 later |
| API-15 | None · none · order source/scope/effective dates/rules | Bearer, JSON, Idempotency-Key | ADMIN only; positive interval and known enums; 201 draft; 400/401/403/409/503 | Same-key replay returns one draft; drafts are not used for calculations | D01 Editor (P2) |
| API-16 | `{id}` order ID · none · revision/verification/reason | Bearer, JSON, Idempotency-Key, order `If-Match` | ADMIN, verified source and current version; 200; 400/401/403/404/409/503 | Transaction advances order and zone generation once; stale version rejected | D01 Publish (P2) |
| API-17 | `{id}` correction ID · none · none | Bearer, Accept | Owner or assigned coordinator; 200; 401/403/404/503 | Read-only; no correction existence leak | W06 Status, N04 Detail |
| API-18 | `{id}` correction ID · none · decision/expectedCaseVersion/reason/evidenceRef | Bearer, JSON, Idempotency-Key, correction `If-Match` | Assigned non-reporter coordinator; 200; 400/401/403/404/409/503 | One transaction conditions correction, case and shift evidence versions | N04 Review, W07 Comparison |
| API-19 | None · required period, optional scoped zone · none | Bearer, Accept | ADMIN and aggregate-only output; 200; 400/401/403/429/503 | Read-only bounded aggregate, no scan and no identifying drill-down | D01 Impact summary (P2) |
| API-20 | None · none · displayName/occupation/skillCodes/dailyWagePaise/preferredLanguage | Bearer, JSON, Idempotency-Key | Pre-bound worker; valid profile fields; 201 create / 200 replay; 400/401/403/409/503 | Conditional one-profile put; same-key replay; another key gets `PROFILE_EXISTS` | W01 Registration |

For all GET routes, mutation idempotency does not apply; clients may retry reads within the common rate and failure limits. For POST/PATCH routes the shared `Idempotency-Key` rule always applies, even where an exact request-specific rule is repeated above.

## 3. Standard errors

All errors use `application/json` and this shape. `fieldErrors` is omitted when no field-level correction is useful. `requestId` is generated server-side and also returned as `X-Request-Id`.

```json
{
  "error": {
    "code": "VALIDATION_FAILED",
    "message": "Check the highlighted fields and try again.",
    "retryable": false,
    "requestId": "01JEXAMPLE8F4Q2M7Z",
    "fieldErrors": [
      { "field": "preferredLanguage", "code": "UNSUPPORTED_VALUE", "message": "Choose English or Hindi." }
    ]
  }
}
```

| HTTP | Stable codes and meaning | Client action |
|---|---|---|
| `400` | `VALIDATION_FAILED`, `INVALID_CURSOR`, `INVALID_FILTER`, `IDEMPOTENCY_KEY_REQUIRED` | Show safe field errors; correct input. Do not retry automatically. |
| `401` | `AUTHENTICATION_REQUIRED`, `TOKEN_INVALID`, `TOKEN_EXPIRED` | Sign in again. Resolve any pending write by looking up the authorised case before retrying. |
| `403` | `FORBIDDEN`, `ROLE_REQUIRED`, `ASSIGNMENT_REQUIRED` | Do not retry or reveal private data. |
| `404` | `NOT_FOUND` | Includes unknown and out-of-scope individual records so guessed IDs reveal no data. |
| `409` | `STALE_VERSION`, `IDEMPOTENCY_CONFLICT`, `PROFILE_EXISTS`, `CASE_REQUIRED`, `INVALID_TRANSITION`, `DUPLICATE_RECEIPT`, `EVIDENCE_CHANGED`, `RECONCILIATION_REQUIRED` | Reload current state or show the existing case. Never auto-replay a stale decision or changed payload. |
| `429` | `RATE_LIMITED` | Respect `Retry-After`; keep the same intent key for a write. |
| `500` | `INTERNAL_ERROR` | Show a safe generic message and request ID. Do not repeat a write with a new key. |
| `503` | `DEPENDENCY_UNAVAILABLE`, `OUTCOME_UNKNOWN` | For reads retry within limits. For writes check status and retry only the same intent with the same key and body. `Retry-After` is supplied when known. |

Do not return DynamoDB keys, raw exception text, stack traces, role internals, tokens or submitted free text in an error. A second worker accessing an existing case receives the same `404 NOT_FOUND` shape as an unknown case.

## 4. Worker endpoints

### API-01 · Read the current worker profile

**GET `/api/v1/me`** · Auth: `WORKER`. Headers: `Authorization`, `Accept`. No path, query or body. Success `200`; errors `401`, `403`, `503`. Read-only and safe to retry. Related component: W01.

```json
{
  "workerId": "W001",
  "displayName": "Ramesh",
  "occupation": "construction_worker",
  "skillCodes": ["excavation"],
  "site": { "siteId": "A", "label": "Site A" },
  "dailyWagePaise": 80000,
  "preferredLanguage": "hi",
  "profileVersion": 1
}
```

`dailyWagePaise` is the agreed profile wage. Individual verified shift rates can override it with evidence. Missing profile returns `404 PROFILE_NOT_FOUND` through the standard error body.

### API-20 · Register the authenticated worker's first profile

**POST `/api/v1/me`** · Auth: pre-bound `WORKER` principal. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`. No path/query parameters. Success `201` for creation or `200` for an exact replay. Errors `400`, `401`, `403`, `409`, `429`, `500`, `503`. Related component: W01.

```json
{
  "displayName": "Ramesh",
  "occupation": "construction_worker",
  "skillCodes": ["excavation"],
  "dailyWagePaise": 80000,
  "preferredLanguage": "hi"
}
```

Require a server-provisioned worker binding; derive `workerId`, site assignment and roster on the server. Never accept `workerId`, `siteId`, role or shift ownership from this body. Validate nonblank bounded name and occupation, supported unique skill codes, positive integer daily wage and language `en` or `hi`. A new profile is conditionally created once. A same-key/same-body retry returns the original profile with `Idempotency-Replayed: true`. A different key after profile creation returns `409 PROFILE_EXISTS` and does not overwrite the record. Two concurrent registrations produce one profile. Response uses the API-01 profile shape and includes the server-assigned site.

### API-02 · Update allowed profile preferences

**PATCH `/api/v1/me`** · Auth: `WORKER`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "profile-1"`. Success `200`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related component: W01.

```json
{
  "preferredLanguage": "hi",
  "skillCodes": ["excavation", "masonry"]
}
```

Allowed fields are `preferredLanguage` (`en` or `hi`) and `skillCodes` (unique supported strings, at most 20). Reject every unknown field, including identity, site, wage and role. Profile version must match `If-Match`; success returns the updated profile and `ETag: "profile-2"`. Same-key replay returns the same update. Another update at an old ETag returns `409 STALE_VERSION`.

### API-03 · Read impact and current calculation

**GET `/api/v1/me/impact?programId=P001&periodId=DEC2026`** · Auth: `WORKER`. Both query parameters are required and must name a catalogue pair available to this worker. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `404`, `503`. Related components: W02 and W03.

```json
{
  "workerId": "W001",
  "programId": "P001",
  "periodId": "DEC2026",
  "caseId": "REQ-001",
  "calculationRevision": 1,
  "restrictionAffectedShifts": 15,
  "affectedShifts": 15,
  "verifiedUnpaidShifts": 15,
  "pendingShifts": 0,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 1200000,
  "currency": "INR",
  "canRequestAssistance": false,
  "snapshotAt": "2026-12-20T10:15:00+05:30"
}
```

Server derives totals from verified calculation and distinct confirmed receipts. `canRequestAssistance` is false when the tuple already has a case, the programme is closed, verified loss is zero or pending evidence could change the total. Pending shifts are reported separately and never folded into the known amount. A verified zero is `0`, not `null`. API-10 is the recovery check if a prior submission outcome is uncertain.

### API-04 · List the worker's shifts

**GET `/api/v1/me/shifts?programId=P001&periodId=DEC2026&status=ALL&limit=20`** · Auth: `WORKER`. Headers: `Authorization`, `Accept`. Required query parameters: `programId`, `periodId`; optional `status` is `ALL`, `AFFECTED`, `PAID`, `EXEMPT`, `UNAFFECTED` or `PENDING_REVIEW`; optional `limit`, `cursor`. Success `200`; errors `400`, `401`, `403`, `404`, `503`. Related component: W03.

```json
{
  "items": [
    {
      "shiftId": "S14",
      "siteId": "A",
      "workDate": "2026-12-14",
      "startAt": "2026-12-14T08:00:00+05:30",
      "endAt": "2026-12-14T16:00:00+05:30",
      "scheduledWorkingMinutes": 480,
      "classification": "AFFECTED",
      "verificationStatus": "VERIFIED",
      "payStatus": "UNPAID",
      "evidenceVersion": 1,
      "applicableOrders": [{ "orderId": "SIM-A", "revision": 1, "sourceRef": "SIM-REF-A" }],
      "lossPaise": 80000,
      "reasonCode": "RESTRICTION_CANCELLED_UNPAID"
    }
  ],
  "nextCursor": null,
  "calculationRevision": 1
}
```

`lossPaise` is an integer for verified shifts and `null` for a pending line. For an exempt, unaffected, paid or excluded verified shift it is `0` with a reason. Each response contains at most one current evidence revision per stable `shiftId`; duplicate roster entries are a data-quality failure, not extra countable shifts.

`restrictionAffectedShifts` counts shifts with verified restriction overlap, independent of whether cancelled time was unpaid. `verifiedUnpaidShifts` counts shifts with a positive, verified unpaid loss. `affectedShifts` is retained as a compatibility alias for `restrictionAffectedShifts`; it must not be used as the unpaid count. For the corrected demo revision the counts are 15 restricted and 13 verified unpaid.

### API-05 · Report a correction on an existing case

**POST `/api/v1/me/corrections`** · Auth: `WORKER`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "case-4"`. Success `201`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related component: W06.

```json
{
  "caseId": "REQ-001",
  "programId": "P001",
  "periodId": "DEC2026",
  "reason": "The contractor confirmed these two shifts were paid.",
  "changes": [
    {
      "shiftId": "S14",
      "expectedEvidenceVersion": 1,
      "changeType": "PAYMENT_STATUS",
      "proposed": { "payStatus": "PAID", "retainedPayPaise": 80000 }
    },
    {
      "shiftId": "S15",
      "expectedEvidenceVersion": 1,
      "changeType": "PAYMENT_STATUS",
      "proposed": { "payStatus": "PAID", "retainedPayPaise": 80000 }
    }
  ]
}
```

Require 1–15 distinct shifts, the worker's own case, current evidence versions, a reason of 1–500 characters and changes allowed for the selected `changeType`. The server does not accept a new total. Only one correction may be pending for a case. Success returns `{ "correctionId": "COR-001", "caseId": "REQ-001", "status": "PENDING", "correctionVersion": 1, "caseVersion": 5 }`. The last verified calculation and receipt remain unchanged pending review. A new report returns `201`; a same-key retry returns the original response with HTTP `200` and `Idempotency-Replayed: true`. A competing report gets `409 STALE_VERSION` or `409 EVIDENCE_CHANGED`.

**Pre-case disagreement:** this endpoint requires an existing case. Before a case, the worker sees the disputed shift as pending and is directed to the assigned contractor for reverification. The P0 demo uses prepared synthetic attestations; the contractor workspace and its write API are P2. Do not count disputed time or create a correction-only assistance case.

## 5. Programme and assistance endpoints

### API-06 · List selectable assistance programmes and periods

**GET `/api/v1/assistance-programmes`** · Auth: `WORKER`. Optional query `periodId` narrows results; no client can widen its server scope. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `503`. Related component: W04.

```json
{
  "items": [
    {
      "programId": "P001",
      "programLabel": "Winter support · Demo programme",
      "periodId": "DEC2026",
      "periodLabel": "December 2026",
      "coverageStart": "2026-12-01T00:00:00+05:30",
      "coverageEnd": "2026-12-16T00:00:00+05:30",
      "opensAt": "2026-12-16T00:00:00+05:30",
      "closesAt": "2026-12-31T23:59:59+05:30",
      "active": true,
      "currency": "INR"
    }
  ],
  "nextCursor": null
}
```

Programme labels are display text, IDs and dates are canonical server data. The worker explicitly selects a returned pair; the client does not invent programme eligibility or silently pick a different period. API-03 supplies the estimate for that exact pair.

### API-07 · Submit or recover one assistance request

**POST `/api/v1/assistance-requests`** · Auth: `WORKER`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`. Success: `201` for a new case; `200` when resolving an existing tuple or replaying a committed intent. Errors: `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related component: W04.

```json
{
  "programId": "P001",
  "periodId": "DEC2026",
  "calculationRevision": 1
}
```

Server derives worker identity and all money. It verifies the pair is active, the current calculation is positive and verified, no pending evidence blocks the amount, and the supplied revision is current. The demo adapter creates one case, its initial `CASE_CREATED` event and an idempotency result atomically within the process. This adapter does not provide durable claims or survive restart; the DynamoDB transaction below remains the required hosted implementation.

```json
{
  "resolution": "CREATED",
  "caseId": "REQ-001",
  "status": "SUBMITTED",
  "caseVersion": 1,
  "calculationRevision": 1,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 1200000,
  "currency": "INR"
}
```

If the tuple is already claimed, return `200` with `resolution: "EXISTING"` and the same authorised `caseId`, without changing case state or adding a creation event. If a key is known, return its original result and `Idempotency-Replayed: true`. A changed payload with that key is `409 IDEMPOTENCY_CONFLICT`. A distinct key racing the tuple must resolve to the winner's ID, never another case.

### API-08 · Read an assistance request

**GET `/api/v1/assistance-requests/{id}`** · Auth: owner `WORKER` or `COORDINATOR` assigned to the case and organisation. Headers: `Authorization`, `Accept`. Success `200`; errors `401`, `403`, `404`, `503`. Related components: W05 and N02.

Response includes `caseId`, `workerId` where permitted, `programId`, `periodId`, `status`, `caseVersion`, `calculationRevision`, `estimatedLossPaise`, `confirmedSupportPaise`, `remainingGapPaise`, `currency`, `timelineSummary`, `receipts`, `pendingCorrectionId` when present, `allowedActions`, current calculation lines and revision summaries. A successful response includes `ETag: "case-<caseVersion>"`. It returns current case state, not an estimate from a stale list index.

Each calculation line separates `restrictionAffectedMinutes` from `eligibleCancelledMinutes`; a shift can remain restriction-affected when verified pay reduces its loss to zero. Revision summaries expose both `restrictionAffectedShifts` and `verifiedUnpaidShifts`.

```json
{
  "caseId": "REQ-001",
  "workerId": "W001",
  "programId": "P001",
  "periodId": "DEC2026",
  "status": "SUPPORT_RECORDED",
  "caseVersion": 4,
  "calculationRevision": 1,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 500000,
  "remainingGapPaise": 700000,
  "currency": "INR",
  "receipts": [{ "receiptId": "RC1", "amountPaise": 500000, "receivedOn": "2026-12-20", "verified": true }],
  "allowedActions": ["REPORT_CORRECTION"]
}
```

### API-09 · Read case history

**GET `/api/v1/assistance-requests/{id}/history?limit=20&cursor=...`** · Auth: case owner or assigned coordinator. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `404`, `503`. Related components: W05, N02, W07.

```json
{
  "items": [
    { "eventId": "EVT-001", "action": "CASE_CREATED", "status": "SUBMITTED", "caseVersion": 1, "calculationRevision": 1, "occurredAt": "2026-12-16T09:00:00+05:30", "reason": null },
    { "eventId": "EVT-004", "action": "RECEIPT_CONFIRMED", "status": "SUPPORT_RECORDED", "caseVersion": 4, "calculationRevision": 1, "occurredAt": "2026-12-20T10:15:00+05:30", "reason": "Simulated receipt verified." }
  ],
  "nextCursor": null
}
```

Events are append-only and ordered by case version. Worker projections do not contain internal actor identifiers. A history read cannot change the case. The local demo adapter keeps this history only in process memory.

### API-10 · List or recover the worker's assistance requests

**GET `/api/v1/me/assistance-requests?programId=P001&periodId=DEC2026&limit=20`** · Auth: `WORKER`. Both pair filters are optional, but if either is supplied both are required. Optional `status`, `limit`, `cursor`. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `503`. Related component: W05 and uncertain-submission recovery.

```json
{
  "items": [
    { "caseId": "REQ-001", "programId": "P001", "periodId": "DEC2026", "status": "SUBMITTED", "caseVersion": 1, "calculationRevision": 1, "estimatedLossPaise": 1200000, "confirmedSupportPaise": 0, "remainingGapPaise": 1200000 }
  ],
  "nextCursor": null
}
```

The lookup uses the authenticated worker's permanent tuple claim and is authoritative for recovery. After a lost response in the same session, first retry the exact POST with its original key. After a sign-out or a new browser session, authenticate and query by `programId` and `periodId`. If a case exists, open it; if none exists, a new-key POST remains safe because the durable tuple claim prevents a second case. The client may keep the unresolved key only in in-memory state; it does not persist an operation key with the language preference.

## 6. Coordinator endpoints

### API-11 · List assigned review requests

**GET `/api/v1/reviewer/requests?periodId=DEC2026&status=SUBMITTED&limit=20&cursor=...`** · Auth: `COORDINATOR`. `periodId` is required; `status`, `limit` and `cursor` are optional. Required server-side assignment scope. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `429`, `503`. Related component: N01.

```json
{
  "items": [
    { "caseId": "REQ-001", "workerDisplayName": "Ramesh", "programId": "P001", "periodId": "DEC2026", "status": "SUBMITTED", "caseVersion": 1, "calculationRevision": 1, "estimatedLossPaise": 1200000, "confirmedSupportPaise": 0, "updatedAt": "2026-12-16T09:00:00+05:30" }
  ],
  "nextCursor": null
}
```

Allowed statuses are the lifecycle values in section 10. Apply organisation and reviewer scope before returning rows or counts. Search by exact case ID may be added as `caseId`; it must perform a scoped base-item read. A GSI result is not proof that a case is absent. Pagination is stable only for each returned page; refresh the detail before any write. Requiring `periodId` matches the bounded reviewer GSI partition in `DATABASE.md` and avoids a table scan across periods.

### API-12 · Review or decide a case

**PATCH `/api/v1/assistance-requests/{id}/review`** · Auth: assigned `COORDINATOR`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "case-<caseVersion>"`. Success `200`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related components: N02 and W05.

```json
{
  "action": "ACCEPT",
  "reason": "Verified shift and site evidence support review.",
  "evidenceRef": "SIM-REVIEW-001"
}
```

P0 actions are `START_REVIEW` (`SUBMITTED` → `UNDER_REVIEW`) and `ACCEPT` (`UNDER_REVIEW` → `ACCEPTED`). Information requests, resubmission, decline, appeal and closure are not enabled and are rejected. `reason` is required, 1–500 characters; acceptance also requires an evidence reference. The assigned reviewer is derived from identity. Acceptance sets no receipt and does not change `confirmedSupportPaise`.

Return the full current case snapshot with incremented `caseVersion`, `ETag: "case-<newVersion>"` and a single timeline event. A same-key retry returns the original snapshot with HTTP `200` and `Idempotency-Replayed: true`. A different action at a stale ETag returns `409 STALE_VERSION`, preserves the newer state and creates no business event. Retain the draft reason in the client, reload, compare and require explicit reconfirmation.

### API-13 · Record a confirmed receipt

**POST `/api/v1/assistance-requests/{id}/receipts`** · Auth: assigned `COORDINATOR`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "case-<caseVersion>"`. Success `201`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related components: N03 and W05.

```json
{
  "providerId": "NGO1",
  "providerReference": "DEMO-5000",
  "amountPaise": 500000,
  "receivedOn": "2026-12-20",
  "evidenceRef": "SIM-PROOF-1"
}
```

Require a positive integer amount in paise, valid received date not in the future, bounded IDs and evidence reference. The authenticated coordinator is the verifier. Only `ACCEPTED` or open `SUPPORT_RECORDED` cases accept a receipt. The demo adapter reserves the normalised provider/reference pair and updates the receipt, totals, case state/version and event under one process lock; durable transactionality is not provided. `ACCEPTED` becomes `SUPPORT_RECORDED`; a later distinct receipt appends to that state. The server computes the total and gap. A repeated provider/reference cannot credit twice, even under a different idempotency key. A new receipt returns `201`; same-key replay returns HTTP `200`, the original snapshot and `Idempotency-Replayed: true`. Both return the case ETag. An amount above the remaining gap returns `409 RECONCILIATION_REQUIRED` without recording it; never create a negative gap or automatic debt.

## 7. Restriction and correction endpoints

### API-14 · Read restrictions relevant to a site and period

**GET `/api/v1/restrictions?siteId=A&periodId=DEC2026`** · Auth: worker bound to that site, assigned contractor, assigned coordinator or `ADMIN`. Both query values are required. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `404`, `503`. Related component: W03; ADMIN D01 later.

```json
{
  "siteId": "A",
  "periodId": "DEC2026",
  "items": [
    { "orderId": "SIM-A", "revision": 1, "authority": "Synthetic authority", "sourceRef": "SIM-REF-A", "publishedAt": "2026-12-01T00:00:00+05:30", "effectiveFrom": "2026-12-01T00:00:00+05:30", "effectiveTo": "2026-12-11T00:00:00+05:30", "zoneId": "Z1", "activityCodes": ["EXCAVATION"], "siteCategories": ["BUILDING"], "exemptions": [], "verificationStatus": "VERIFIED" }
  ]
}
```

Return only orders the caller may inspect. Times are half-open `[effectiveFrom, effectiveTo)`. A worker cannot substitute AQI readings for an order or request another site's information. Synthetic order references visibly begin `SIM-`.

### API-15 · Create an unpublished restriction draft · P2

**POST `/api/v1/restrictions`** · Auth: `ADMIN`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`. Success `201`; errors `400`, `401`, `403`, `409`, `429`, `500`, `503`. Related component: D01, deferred.

```json
{
  "authority": "Synthetic authority",
  "sourceRef": "SIM-REF-C",
  "zoneId": "Z1",
  "effectiveFrom": "2026-12-20T00:00:00+05:30",
  "effectiveTo": "2026-12-21T00:00:00+05:30",
  "activityCodes": ["EXCAVATION"],
  "siteCategories": ["BUILDING"],
  "exemptions": [],
  "verified": false,
  "reason": "Synthetic planning record."
}
```

Validate positive duration, known zone/activity/category IDs and bounded reason. Creates an immutable draft revision; no request is evaluated against it. Never label a `SIM-` reference as an official source. Same-key retry returns the same draft; changed payload conflicts.

### API-16 · Publish a restriction revision · P2

**POST `/api/v1/restrictions/{id}/publish`** · Auth: `ADMIN`. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "order-<orderVersion>"`. Success `200`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related component: D01, deferred.

```json
{ "revision": 2, "verified": true, "verificationRef": "SIM-VERIFY-2", "reason": "Corrected effective end time." }
```

Require verified source status and a revision that passes the order validation rules. Publish the immutable revision and zone/day generation atomically with an audit event. Re-evaluation never creates a new assistance case. Stale ETag returns `409 STALE_VERSION`; same-key replay creates no second publication event.

### API-17 · Read a correction

**GET `/api/v1/corrections/{id}`** · Auth: correction owner or assigned `COORDINATOR`. Headers: `Authorization`, `Accept`. Success `200`; errors `401`, `403`, `404`, `503`. Related components: W06 and N04.

```json
{
  "correctionId": "COR-001",
  "caseId": "REQ-001",
  "status": "VERIFIED",
  "correctionVersion": 2,
  "beforeRevision": 1,
  "afterRevision": 2,
  "reason": "The contractor confirmed these two shifts were paid.",
  "changes": [
    { "shiftId": "S14", "oldEvidenceVersion": 1, "newEvidenceVersion": 2, "oldPayStatus": "UNPAID", "newPayStatus": "PAID" },
    { "shiftId": "S15", "oldEvidenceVersion": 1, "newEvidenceVersion": 2, "oldPayStatus": "UNPAID", "newPayStatus": "PAID" }
  ],
  "reviewReason": "Synthetic contractor records verified.",
  "caseVersion": 6
}
```

The endpoint returns the correction's original proposal plus decision and current revision references. Only the owner and an assigned reviewer can read it. No correction-ID existence is disclosed across scopes.

### API-18 · Review a correction

**PATCH `/api/v1/corrections/{id}/review`** · Auth: assigned `COORDINATOR`, not the reporter. Headers: `Authorization`, `Content-Type`, `Idempotency-Key`, `If-Match: "correction-<correctionVersion>"`. Success `200`; errors `400`, `401`, `403`, `404`, `409`, `429`, `500`, `503`. Related component: N04, with W07 comparison.

```json
{
  "decision": "VERIFY",
  "expectedCaseVersion": 5,
  "reason": "The contractor confirmed both shifts were paid.",
  "evidenceRef": "SIM-PAYROLL-14-15"
}
```

`decision` is `VERIFY` or `REJECT`; require a 1–500 character reason and evidence reference for verification. Check correction ETag, expected case version, assignment, non-reporter reviewer and every expected shift evidence version in one transaction. Verification appends new evidence and calculation revision, updates the same case and gap, retains receipts/status, clears its pending correction pointer and records an immutable before/after event. Rejection appends the outcome and reason and leaves all calculation values unchanged. A replay does not generate another revision. A stale case or evidence returns `409` and publishes no partial change.

## 8. Deferred analytics endpoint

### API-19 · Read administrative impact aggregates · P2

**GET `/api/v1/analytics/impact?periodId=DEC2026&zoneId=Z1`** · Auth: `ADMIN`. `periodId` is required; `zoneId` is optional but scoped to an assigned administrative zone. Headers: `Authorization`, `Accept`. Success `200`; errors `400`, `401`, `403`, `429`, `503`. Related component: D01, deferred by FR-009.

```json
{
  "periodId": "DEC2026",
  "zoneId": "Z1",
  "distinctWorkers": 2,
  "affectedShifts": 15,
  "pendingShifts": 1,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 500000,
  "currency": "INR",
  "asOf": "2026-12-20T10:15:00+05:30"
}
```

Return aggregate values only, with distinct workers separated from shift counts. Suppress small identifying drill-downs. Read prepared aggregate rows or bounded assignment lists; never scan the table on an interactive route.

## 9. Shared synthetic API fixtures

All money fields below are integer paise. The original and corrected calculation bodies are copy-ready and match the product's demonstration values. Both belong to **case `REQ-001`**, worker `W001`, programme `P001`, period `DEC2026`; correction updates the calculation pointer, not the case identity.

### Original and corrected calculation records

```json
{
  "workerId": "W001",
  "periodId": "DEC2026",
  "restrictionAffectedShifts": 15,
  "affectedShifts": 15,
  "verifiedUnpaidShifts": 15,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 500000,
  "remainingGapPaise": 700000,
  "revision": 1
}
```

```json
{
  "workerId": "W001",
  "periodId": "DEC2026",
  "restrictionAffectedShifts": 15,
  "affectedShifts": 15,
  "verifiedUnpaidShifts": 13,
  "estimatedLossPaise": 1040000,
  "confirmedSupportPaise": 500000,
  "remainingGapPaise": 540000,
  "revision": 2
}
```

The server calculates `remainingGapPaise = max(0, estimatedLossPaise - confirmedSupportPaise)`. `restrictionAffectedShifts` remains 15 across the correction because paid cancellations are still restriction-affected; `verifiedUnpaidShifts` falls from 15 to 13. `affectedShifts` remains a compatibility alias for the restriction count. Acceptance alone does not change the confirmed amount. Record the correction as two shifts moving from unpaid to paid; do not change the two original records.

### Zero confirmed support after acceptance

```json
{
  "caseId": "REQ-001",
  "status": "ACCEPTED",
  "caseVersion": 3,
  "calculationRevision": 1,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 1200000,
  "receipts": []
}
```

### Pending shift verification

```json
{
  "shiftId": "S15",
  "classification": "AFFECTED",
  "verificationStatus": "PENDING_REVIEW",
  "payStatus": "UNKNOWN",
  "lossPaise": null,
  "reasonCode": "PAYMENT_EVIDENCE_MISSING",
  "nextActor": "CONTRACTOR"
}
```

`null` is unknown and is not included in verified totals. It is not a zero-loss shift.

### Duplicate submission and resolved tracking ID

```http
HTTP/1.1 200 OK
Idempotency-Replayed: false
```

```json
{
  "resolution": "EXISTING",
  "caseId": "REQ-001",
  "status": "SUBMITTED",
  "caseVersion": 1,
  "calculationRevision": 1,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 1200000
}
```

A same-key replay of the committed request uses `Idempotency-Replayed: true`. Both responses refer to the same `REQ-001`; neither causes a second `CASE_CREATED` event.

### Exempt construction site

```json
{
  "shiftId": "B01",
  "siteId": "B",
  "classification": "EXEMPT",
  "verificationStatus": "VERIFIED",
  "applicableOrders": [
    { "orderId": "SIM-A", "revision": 1, "exemptionClause": "SIM-EXEMPT-A" },
    { "orderId": "SIM-B", "revision": 1, "exemptionClause": "SIM-EXEMPT-B" }
  ],
  "lossPaise": 0,
  "reasonCode": "VERIFIED_EXEMPTION"
}
```

### Partially cancelled shift

```json
{
  "shiftId": "S-PARTIAL-01",
  "scheduledWorkingMinutes": 480,
  "eligibleCancelledMinutes": 240,
  "shiftPayPaise": 80000,
  "expectedCancelledPayPaise": 40000,
  "retainedPayPaise": 10000,
  "lossPaise": 30000,
  "rounding": "HALF_UP_ONCE_PER_SHIFT"
}
```

### Network retry after an unknown response

```http
POST /api/v1/assistance-requests
Authorization: Bearer <access-token>
Idempotency-Key: demo-submit-w001-p001-dec2026
Content-Type: application/json

{"programId":"P001","periodId":"DEC2026","calculationRevision":1}
```

Retry the identical method, body and key. The response is the original result with `Idempotency-Replayed: true`; query API-10 after reauthentication if the browser session was lost.

### Stale reviewer update

```http
HTTP/1.1 409 Conflict
```

```json
{
  "error": {
    "code": "STALE_VERSION",
    "message": "Another reviewer updated this case. Reload the latest details before deciding.",
    "retryable": false,
    "requestId": "01JESTALECASE"
  }
}
```

### Unauthorised cross-worker access

```http
GET /api/v1/assistance-requests/REQ-001
Authorization: Bearer <W002-access-token>
```

Response is `404 NOT_FOUND` with the same safe shape as an unknown ID. It contains no case ID, worker name, status, amounts, event or indication that `REQ-001` exists.

### Declined request

```json
{
  "caseId": "REQ-DECLINED-01",
  "status": "DECLINED",
  "caseVersion": 5,
  "decisionReason": "The submitted shift evidence did not verify unpaid cancellation.",
  "allowedActions": ["REQUEST_APPEAL"],
  "estimatedLossPaise": 0,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 0
}
```

`DECLINED` and appeal actions belong to P1 FR-010. This is a synthetic response fixture only; do not expose a decline button until that transition is implemented and tested.

### Corrected wage record

```json
{
  "caseId": "REQ-001",
  "correctionId": "COR-WAGE-01",
  "status": "PENDING",
  "changes": [
    {
      "shiftId": "S16",
      "expectedEvidenceVersion": 1,
      "changeType": "WAGE",
      "proposed": { "verifiedShiftPayPaise": 85000 }
    }
  ],
  "reason": "The agreed shift wage was recorded as 80000 paise instead of 85000 paise."
}
```

The proposed wage is not a financial total and does not affect the calculation until an independent reviewer verifies evidence. This standalone example does not change the Ramesh 13-shift/1,040,000-paise fixture.

## 10. Lifecycle and implementation boundary

| Current state | P0 action | Next state | Who can act |
|---|---|---|---|
| No case | Submit valid, current, positive verified estimate | `SUBMITTED` | Worker owner |
| `SUBMITTED` | Start review | `UNDER_REVIEW` | Assigned coordinator |
| `UNDER_REVIEW` | Accept | `ACCEPTED` | Assigned coordinator |
| `ACCEPTED` | Record first confirmed receipt | `SUPPORT_RECORDED` | Assigned coordinator |
| `SUPPORT_RECORDED` | Record a distinct later receipt | `SUPPORT_RECORDED` | Assigned coordinator |
| Any case with permitted evidence correction | Report → independent verify/reject | Same lifecycle state; new calculation only on verify | Worker owner, then assigned independent coordinator |

P1 additionally enables information request/resubmission, decline/independent appeal and the two closure paths defined in PRD.md. A correction does not create a new case or silently reopen a closed case. No API claims an actual payment transfer; it records a verified receipt.

The Spring implementation should use request/response DTOs with these exact field names, Bean Validation for shape/range and service checks for identity, ownership, state and cross-record rules. Controllers must not calculate loss, trust client totals or access DynamoDB directly. Until a route is implemented, the frontend must not present fixture data as a successful live call.
