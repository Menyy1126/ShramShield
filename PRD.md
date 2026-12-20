# ShramShield | Product requirements document

**Team Menix · Winter Hacks 2026**  
**Product owners** Mensi Borad and Damini Talaviya · **Revision** 1.0 · **19 December 2026**  
**Delivery target** 20 December 2026 · **Status** Proposed implementation baseline. No delivery or test results are implied.

> A worker should be able to answer four questions in their preferred language. Which shifts did I lose? How much income did I lose? What support has been confirmed? How do I fix a mistake without starting over?

This document governs product behaviour, access, calculation rules and acceptance tests. Sections 3–8 define the rules, section 10 sets priorities and section 12 maps each essential requirement to its owner and proof. When scope changes, update the rule and its test together. Never weaken the financial, privacy or uniqueness rules to meet a deadline.

[Features](#3-core-product-features) · [Demo fixture](#4-signature-demonstration-scenario) · [API contract](#5-technology-stack-and-implementation-contract) · [Workflows](#9-product-workflows) · [Priorities](#10-mvp-prioritisation) · [Acceptance tests](#12-acceptance-criteria-and-verification)

## 1. Product vision

ShramShield helps construction workers in India document income lost during winter pollution restrictions and coordinate assistance with contractors and welfare organisations. A worker can trace an estimate to the shifts that caused it and follow one case through review, support and corrections.

### 1.1 Evidence and boundaries

| Evidence class | What the team can say |
|---|---|
| Documented context | India’s Commission for Air Quality Management (CAQM) has described winter particulate pollution in Delhi and the contribution of multiple sources. Under the Graded Response Action Plan (GRAP), specific construction and demolition activities in the National Capital Region (NCR) have faced restrictions. See the [Ministry’s winter pollution review](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2230850&lang=2&reg=48) and [example GRAP measures](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2093226&lang=2&reg=3). |
| Why the order matters | On 17 November 2026 the Ministry reported that a separate construction restriction with exemptions continued after GRAP Stage III was revoked. The engine must check each applicable order independently. See the [dated Ministry notice](https://www.pib.gov.in/PressReleaseIframePage.aspx?PRID=2337619&lang=2&reg=48). These examples do not establish current rules for a particular site or the rest of India. |
| Product hypotheses | A cancelled unpaid day may leave a worker short of money for food, rent or travel. Paper lists, calls and messages may make it hard to reconcile attendance, spot repeated requests or explain decisions. Validate these hypotheses with workers, contractors and coordinators before a real rollout. No user study or impact estimate is claimed. |
| Simulation | All people, wages, sites, orders, exemptions, assignments, programmes and support records in section 4 are invented fixtures. Mark them **Demo data** on screen and in the video. No government or NGO partnership, legal entitlement, compensation rule or payment service is implied. |

Workers get a readable estimate, a stable tracking ID and a correction route. Contractors can verify a roster once and resolve disputed attendance. Coordinators get a scoped queue, a single case for the period and a record of support already confirmed.

The product records evidence and coordinates support. It does not order a site to close, determine legal eligibility, guarantee money or move funds. Later versions could reuse shift verification for heat, flooding or other stoppages after separate rules and sources are validated.

### 1.2 Repository baseline rechecked on 19 December

| Verified repository evidence | Implication |
|---|---|
| Local `develop` at `9f885b4` with a clean starting tree. Local `main` and cached `origin/main` point to `ae2c79b`. The previous audit identified `main` as the default branch. | Confirm the submitted branch contains the working product before recording the repository link. |
| [Maven configuration](backend/pom.xml#L9-L73), [wrapper](backend/.mvn/wrapper/maven-wrapper.properties#L1-L3), [application entry](backend/src/main/java/com/menix/backend/BackendApplication.java#L1-L13) and [configuration](backend/src/main/resources/application.yaml#L1-L20) | Preserve Java 21, Spring Boot 4.2.1, `com.menix.backend`, Maven Wrapper and port 8081. Health and info are configured with health details hidden. |
| [SystemController](backend/src/main/java/com/menix/backend/controller/SystemController.java#L9-L22) reports `1.0.0`. Maven declares `0.0.1-SNAPSHOT`. The local ignored `backend/target/backend-0.0.1-SNAPSHOT.jar` contains only `BackendApplication.class` under application classes. | The source contains the status route, but the artifact lacks its controller. Baseline verification must precede feature implementation. Neither endpoint was live-tested for this PRD. |
| [Existing test](backend/src/test/java/com/menix/backend/BackendApplicationTests.java#L6-L11) only loads the application context. `frontend/`, `infrastructure/`, `data/`, `docs/` and `.github/workflows/` are empty. | Domain services, UI, database, authentication, CI and deployment are planned work. No cloud account inventory was performed. |

## 2. Target users and permissions

Each actor uses an individual authenticated identity. The server maps it to a role and scope. In an isolated local demo the server may select a fixed synthetic principal through a test-only authentication setup subject to section 8. Users cannot assign themselves roles or change ownership.

| Role | Problem and goal | Pages and responsibilities | Ownership, authentication and limits |
|---|---|---|---|
| Construction worker | Uncertain wages and case status. Understand loss and request help once. | My profile, shifts, loss details, request, case timeline and corrections. Review shifts, submit, respond, appeal and report errors. | Own profile and cases through a worker identity. Can edit preferences and propose factual changes. Cannot certify pay, decide a case or read another worker’s data. |
| Contractor | Attendance and pay records may disagree. Verify what happened at an assigned site. | My sites, roster, shift verification and evidence requests. Supply schedules, cancellations, wages and paid status. | Contractor account bound to assigned sites. May attest only assigned work records. Cannot see welfare decisions, confirm support or approve their own correction. |
| NGO / welfare coordinator | Repeated requests and incomplete evidence slow decisions. Reconcile support reliably. | Assigned queue, case detail, evidence, corrections and support history. Review, request information, decide, verify corrections and record confirmed support. | Coordinator account scoped to an organisation and assigned cases. Read only necessary worker and shift fields. Cannot change raw attestations, publish orders or review an unassigned case. |
| System administrator | Orders change and data quality varies. Maintain trustworthy reference data. | Restrictions, site impact, verification status, aggregate statistics, assignments and redacted audit history. Version orders and manage scope. | Named administrator account with MFA for hosted access. Owns reference data and assignments. No routine personal financial access, case decisions, self-elevation or audit deletion. |

### Permission matrix

A dash means denied. A page grants no rights by itself. Every API action must check its own scope.

| Resource or operation | Worker | Contractor | Coordinator | Administrator |
|---|---|---|---|---|
| Worker profile | Own, edit allowed fields | Assigned roster minimum | Assigned case minimum | Aggregates only |
| Worksite and shift evidence | Read own, dispute | Record and attest assigned | Inspect assigned evidence | Verification counts |
| Restriction versions and exemptions | Read relevant | Read relevant | Read relevant | Create, verify, supersede |
| Loss and calculation history | Read own | — | Read assigned | Aggregates only |
| Create case, respond or appeal | Own | — | — | — |
| Case details and timeline | Own | — | Assigned | Redacted audit only |
| Request information or decide | — | — | Assigned | — |
| Report / verify correction | Report own | Supply evidence | Verify assigned | — |
| Confirm and record financial support | Read own | — | Assigned | Aggregates only |
| Manage assignments and role bindings | — | — | — | Authorised scope, audited |
| Rewrite history or delete a decision | — | — | — | — |

## 3. Core product features

The priority in each requirement heading applies to its entire definition. Later extensions have separate identifiers. In P0, verified synthetic inputs may stand in for contractor and administrator screens. The calculation, persistence, review and correction paths must execute.

### FR-001 · P0 · Worker registration and profile

Bind an opaque worker ID to one authenticated subject. Capture a synthetic display name, occupation, skills, assigned worksite, scheduled shifts, agreed daily wage in integer paise and preferred language (English or Hindi). Allow a worker to review the data before saving and return to the same profile after sign-in.

- Require a valid site assignment, an occupation, a positive agreed wage and valid shift dates. A skills list may be empty. Allow only one profile per subject.
- A shift has a stable ID, worker, site, category, activity, start/end, unpaid breaks, holiday flag, agreed shift pay, evidence version, cancelled intervals, pay status and attestation. Reject duplicate roster entries for the same scheduled work. Flag conflicting or overlapping assignments for review.
- One demo working day has one shift. Where a day has several shifts, require explicit pay allocations whose sum fits the agreed daily total. Never copy a full daily wage onto each shift.
- A worker may change language or skills directly. Before a case exists, direct a disputed shift to the assigned contractor for reverification. An edit to a verified wage, attendance or cancellation follows FR-006. Keep earlier evidence available.

### FR-002 · P0 · Intelligent restriction engine

For each scheduled shift, compare verified worksite zone, activity and site category with each potentially applicable order. Use explicit zone IDs for the demo. AQI can provide context only. **An AQI reading alone can never suspend work or establish income loss.**

Each order needs a stable ID, issuing authority, official source reference, publication timestamp, immutable version, effective start and end, duration, geography, covered activities, site categories, exemptions and verification status. A demo source uses a conspicuous `SIM-` reference instead of a purported official notice. Missing or disputed evidence that could change a decision requires review.

Use half-open intervals `[start, end)`. Store instants with offsets and present dates in `Asia/Kolkata`. Derive duration from effective boundaries and reject nonpositive or contradictory ranges. Split at amendments and withdrawals. Use the verified version effective for each segment, retain superseded versions and re-evaluate affected shifts if a correction applies retrospectively. A newer order never silently cancels another independent order.

| Classification | Decision and explanation shown |
|---|---|
| Affected | At least one matched, non-exempt interval. Show location, activity, category, order ID/version, source and exact covered time. Cancellation and pay still need separate evidence. |
| Unaffected | Verified scope or time excludes the shift. Identify the mismatch, such as another zone or a shift starting when the order ends. |
| Exempt | Covered work qualifies for a verified exemption for every otherwise applicable order. Show the applicable clause and evidence. An exemption under one order cannot override another. |
| Pending review | Missing location, ambiguous category, uncertain exemption, conflicting version or unverified source could change the result. Show the missing fact, responsible verifier and next action. Count no disputed time. |

Evaluate per interval first. If unresolved evidence could alter the total, label the shift pending and withhold it from the confirmed calculation until resolved. Otherwise use affected before exempt before unaffected. Save the evaluated version set and reasons even for zero loss.

### FR-003 · P0 · Shift-based income loss

Count only verified cancellations caused by an applicable restriction. An affected site, planned absence or missing payment record alone is insufficient. Exclude regular holidays, fully paid shifts, worked time, unpaid breaks and unrelated absences. Put incomplete evidence in a visible pending list.

1. Select one current verified revision per worker and shift. Deduplicate by stable shift ID. Resolve duplicate or contradictory roster entries before calculation.
2. Merge overlapping non-exempt order windows. Intersect their union with scheduled working time and verified cancelled intervals. Count each lost minute once. Separately record the verified pay that would have been earned **for those intervals**.
3. For a fixed-rate demo shift, compute that expected amount as `roundHalfUp(shiftPayPaise × eligibleMinutes / scheduledWorkingMinutes)` once per shift. Require positive working minutes and a verified rate. Use verified interval amounts for irregular pay. If those amounts cannot be allocated reliably, request review.
4. Subtract only verified wages retained **for those same cancelled intervals**. If evidence already gives the verified net shortfall, use it once after checking it against the expected amount. Never subtract worked-time pay, total daily pay or assistance a second time. Conflicting or out-of-range inputs go to review.
5. Sum unique shift losses in integer paise. Store a new immutable calculation revision with inputs, source versions, shift exclusions, minute totals, expected and retained pay, rounding, reason, actor and timestamp. Never use binary floating point for money.

**Partial-day check.** For an ₹800 shift with 480 working minutes, 240 verified cancelled minutes correspond to ₹400. If the worker earned ₹400 for worked time and received ₹100 for cancelled time, loss is ₹300. A second order covering the same 240 minutes changes nothing. A fully paid cancellation contributes zero.

**Period totals.** `loss = sum(verified shift losses)`. `confirmed = sum(distinct confirmed financial records for this case)`. `gap = max(0, loss − confirmed)`. Show excess support separately for review if confirmed exceeds corrected loss. Do not create debt, reverse support or change the case outcome automatically. Show pending shifts separately from verified totals.

### FR-004 · P0 · Assistance request management

A worker reviews the programme, period, verified estimate and evidence summary before confirming. Validate ownership, active programme, matching period, positive verified loss, current calculation revision and required fields on the server. Return an opaque tracking ID and an initial `SUBMITTED` timeline entry.

- **Business uniqueness** is exactly one case per `(workerId, programId, periodId)`, including closed cases. Derive the worker from the authenticated principal and use canonical server-managed programme and period IDs. A new shift, correction, reviewer, NGO, restriction version or retry never creates another case for that tuple.
- **Retry identity** is an opaque client-generated `Idempotency-Key` per submission intent. Retain it through uncertain outcomes. Scope the key to the actor and operation and bind it to a canonical request fingerprint. Same key and payload return the original result. Changed payload with the same key returns `409`. Check authorised prior outcomes before revalidating a now-stale calculation.
- **Atomic create.** In one DynamoDB `TransactWriteItems` operation conditionally claim the tuple, write the case, the single creation event and the idempotency result, and guard the input revision. Use distinct item keys and a conditional put on the unique tuple. No check-then-insert race. Keep the tuple for the life of the case.
- A different key for the same tuple returns the existing authorised case with a clear duplicate message. Bind that key to the existing result conditionally. Never overwrite the original submission. After a conflict, read the committed key and tuple consistently. Retry transient contention with bounded backoff. If the outcome remains uncertain, offer status lookup and same-key retry.
- Every later mutation also needs an operation key, a current version and one atomic state-and-history write. A replay never duplicates a decision, correction or support record. An audit event for a failed attempt must never be labelled as case creation.

See [DynamoDB conditional writes](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/Expressions.ConditionExpressions.html) and [transactions](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/transaction-apis.html). The service’s ten-minute transaction token window cannot enforce permanent case uniqueness.

### FR-005 · P0 · NGO review and assistance tracking

Assign a new case to a permitted coordinator through a preconfigured programme assignment. Show the case ID, current version, calculation revision and timeline. Require an expected case version on all updates. A stale write returns `409`, preserves the newer decision and asks the reviewer to reload.

The demo must execute submission, review, acceptance and confirmed support. FR-010 adds the follow-up and closure paths. This is the complete allowed transition list. All other transitions are denied.

| From | To | Actor and guard | Scope |
|---|---|---|---|
| No case | SUBMITTED | Owner submits a valid request | FR-004 |
| SUBMITTED | UNDER_REVIEW | Assigned coordinator opens review explicitly | FR-005 |
| UNDER_REVIEW | ACCEPTED | Assigned coordinator records reason against current verified evidence | FR-005 |
| ACCEPTED | SUPPORT_RECORDED | Assigned coordinator records a distinct confirmed financial receipt | FR-005 |
| UNDER_REVIEW | NEEDS_INFORMATION | Assigned coordinator identifies missing information and action | FR-010 |
| NEEDS_INFORMATION | RESUBMITTED | Owner supplies requested information | FR-010 |
| RESUBMITTED | UNDER_REVIEW | Assigned coordinator resumes review | FR-010 |
| UNDER_REVIEW | DECLINED | Assigned coordinator explains the decision and appeal route | FR-010 |
| DECLINED | APPEAL_REQUESTED | Owner provides an appeal reason | FR-010 |
| APPEAL_REQUESTED | UNDER_REVIEW | Newly assigned independent coordinator opens the appeal | FR-010 |
| SUPPORT_RECORDED | CLOSED | Assigned coordinator confirms reconciliation and no pending dispute | FR-010 |
| DECLINED | CLOSED | Assigned coordinator records the worker’s explicit choice to end review | FR-010 |

**Acceptance never counts as money received.** Require a positive integer amount in paise, confirmed receipt date, provider, unique provider reference, evidence of receipt and verifier. Pledges, in-kind offers and unverified records contribute zero to financial assistance. Use a simulated receipt for the demo. A duplicate provider reference must never increase the sum or create another confirmation. Later distinct receipts on an open `SUPPORT_RECORDED` case append events without a state transition. Flag a proposed amount above the remaining gap for reconciliation before recording.

Every transition records actor, time, reason, previous and new state, case version and calculation revision. Preserve all decisions. A closed case is terminal for decisions. An evidence correction can add a revision and a review flag without reopening the case or silently changing a decision.

### FR-006 · P0 · Income correction and recalculation

From a shift or case, the owner selects disputed entries, proposes attendance, wage or payment changes and supplies a reason. Display the current figures and a pending marker. Preserve the verified values until the assigned coordinator checks the evidence against the contractor attestation or a verified synthetic record.

- A reviewer other than the reporter accepts or rejects with a reason. Rejecting appends the outcome and leaves totals unchanged. A stale evidence or case version blocks the write and requires a reload.
- On approval, recalculate all affected shifts automatically under FR-002 and FR-003. Apply the same revision process to verified order amendments. A retry of the same approval cannot create another revision.
- Publish the evidence revision, old and new totals, calculation reference, gap and audit event together under a version condition. If any step fails, retain the last complete view. Never mix revisions. If the loss falls to zero, retain the case and flag it for reconciliation. Keep the case ID, financial receipts and lifecycle state intact.
- Show a before-and-after explanation with the affected shifts, reason, reviewer, timestamp and source versions. Flag material changes for the reviewer. Financial records can only change through a separately verified ledger action.

### FR-007 · P0 · Worker dashboard

Open on the selected support period. Lead with estimated loss, confirmed financial assistance and remaining gap. Distinguish affected, verified unpaid, paid, excluded and pending shifts. A paid cancellation can remain affected. Let the worker inspect order sources, exemptions, shift arithmetic and earlier revisions.

Show the current case ID, status, latest action, next step and correction history. Offer **Request support** only when eligible and no case exists. Otherwise offer **Track request** or **Report a mistake**. Show “No verified loss yet” separately from a load failure. Never render an unavailable balance as zero.

### FR-008 · P0 · NGO dashboard

Open on assigned pending work. Show queue counts, case ID, synthetic worker alias, programme, period, status, missing evidence, last change and verification flags. Filter by status and period and search by exact case ID within the authorised queue. Include pending corrections.

Open a case to inspect shift breakdown, current version, decisions, assistance history and verified receipts. Confirm the reason and amount before saving. After a successful action, refresh counts, timeline and totals. On a conflict, retain the draft explanation, reload the current case and require explicit confirmation. Never overwrite automatically.

### FR-009 · P2 · Administrator dashboard

Provide versioned order entry, source verification, exemptions, worksite impact counts, aggregate worker statistics, data verification queues, assignment management and a redacted audit trail. Filter by period, zone and verification state. Count distinct workers separately from affected shifts. Show pending data separately and suppress identifying drill-downs. Require a reason and a preview of affected records before publishing amendments. Verify by changing a simulated order and comparing the affected site counts and retained prior version.

### FR-010 · P1 · Information requests, appeals and closure

Implement every follow-up transition marked FR-010 in the table. Display the precise outstanding question, reason, responsible party and next permitted action. Retain the same ID through resubmission or appeal. Verify the information loop, independent appeal, both closure routes and rejection of invalid transitions. Until enabled, hide unsupported actions and reject them server-side.

### FR-011 · P2 · Contractor workspace

Allow roster and shift evidence entry for assigned sites, with validation, version history and a dispute response. Reject off-site access. Verify that an attestation can feed a correction but cannot independently approve one.

### FR-012 · P3 · Expansion beyond the demo

Before real use, validate wage rules, programme boundaries, evidence standards, grievance handling, data retention and language quality with intended users and authorised partners. Pilot additional hazard types only with independently reviewed sources and acceptance fixtures. Defer live government integrations, advanced maps and complex AI until a concrete user need and reliable data justify them.

## 4. Signature demonstration scenario

**TEST-001 is the primary release walkthrough.** The following fixture is simulated, including the receipt. All values use INR. The programme `DEMO-WINTER` has one support period `DEMO-DEC-01-15` covering 1–15 December 2026 inclusive in India. Use synthetic worker Ramesh, a separate worker, a contractor, an assigned reviewer and an administrator. Use individual synthetic accounts.

- Ramesh has 15 distinct scheduled shifts, S01–S15, one per day from 08:00 to 16:00 IST at site A. Each is a verified working day in this fixture, with no breaks or holidays and agreed pay of 80,000 paise. Each is initially confirmed cancelled and unpaid for the covered activity.
- Simulated order `SIM-A` v1 covers the demo zone, site category and excavation from 1 December 00:00 to 11 December 00:00. `SIM-B` v1 covers the same scope from 8 December 00:00 to 16 December 00:00. Both times use IST and exclusive ends. Days 8–10 overlap. Ten plus eight minus three yields 15 covered shifts.
- A separate site B, assigned to the same synthetic contractor, has verified matching exemptions under both orders. Show its exemption reasons and zero eligible loss. Its shifts do not enter Ramesh’s totals.

| Checkpoint | Verified unpaid shifts | Estimated loss | Confirmed assistance | Remaining gap |
|---|---:|---:|---:|---:|
| Original calculation, submitted or accepted | 15 | ₹12,000 | ₹0 | ₹12,000 |
| One confirmed simulated receipt | 15 | ₹12,000 | ₹5,000 | ₹7,000 |
| S14 and S15 verified fully paid | 13 | ₹10,400 | ₹5,000 | ₹5,400 |

**Exact checks in paise**  
Original loss = 15 × 80,000 = 1,200,000. Original gap after support = 1,200,000 − 500,000 = 700,000.  
Corrected loss = 13 × 80,000 = 1,040,000. Updated gap = 1,040,000 − 500,000 = 540,000. The ₹1,600 difference is two paid shifts.

1. Sign in as Ramesh and inspect the 15-shift breakdown. Use the contractor’s scoped test response for site B to show the exemption. Show both orders on S08 and count its pay once.
2. Submit and simulate loss of the response **after** database commit. Restore connectivity and retry with the same key. Repeat with a fresh key for the same tuple. Both return the original ID. Confirm one case and one creation event.
3. Open the case in two assigned reviewer sessions at the same version. Start review in one. Reject the stale action in the other with `409`. Refresh, accept and show ₹0 received. Record one verified simulated receipt for ₹5,000. Confirm ₹7,000 remains.
4. Report S14 and S15 together as paid. Show the unchanged original amount while pending. Verify both in one correction. Display the updated totals, same case ID, unchanged receipt, both calculation revisions and the reason.
5. Attempt direct access as the other worker. Return no record data and allow no change. Capture redacted AWS persistence evidence and automated results for the same build.

## 5. Technology stack and implementation contract

| Area | Agreed choice and boundary |
|---|---|
| Frontend | React.js, JavaScript and JSX, Vite, Tailwind CSS, Axios and React Router. Use one API client and page-level loading, error and retry states. |
| Backend | Java 21, Spring Boot 4.2.1, Spring Web MVC, Maven Wrapper, Bean Validation and Spring Boot Actuator. Keep one application under `com.menix.backend`. Controllers validate, services authorise and coordinate, pure engines calculate and repositories persist. |
| Database | Amazon DynamoDB through AWS SDK for Java v2. Support direct case lookup, tuple uniqueness, ordered history and scoped queue queries. Keep clients reusable. No full-table scan in an interactive path. |
| Identity | Amazon Cognito. Authenticate the subject and enforce application roles and resource scope on the server. |
| Cloud | AWS Lambda, Amazon API Gateway, AWS SAM, Amazon CloudWatch and AWS Amplify Hosting. Preserve local port 8081. Verify a compatible HTTP adapter or handler before claiming a working Lambda deployment. |
| Quality | JUnit and Mockito for backend rules, Vitest for frontend behaviour and GitHub Actions for automated checks. Database concurrency proof requires the isolated backing store. |

Keep JavaScript and JSX throughout the frontend. Exclude TypeScript, an Express production backend, additional microservices and unrelated infrastructure. Any stack change requires team approval.

### ENG-001 · P0 · Baseline gate

Before feature work, use the Maven Wrapper to perform a fresh verification and packaging run. Inspect the resulting executable archive for the controller and start **that artifact** on 8081. Verify `GET /actuator/health` gives HTTP 200 and `UP` without internal details, and `GET /api/v1/system/status` gives HTTP 200, ShramShield, Menix, RUNNING and the Maven build version. Preserve the route and response fields. Resolve the version mismatch through build metadata and add regression checks. Do not reuse the stale JAR.

### ENG-002 · P0 · Shared API contract

Agree on examples for successful, duplicate, pending, invalid, forbidden, stale and unavailable outcomes before building either side. These proposed routes are relative to `/api/v1`. The existing system route remains separate from these proposed business endpoints.

| Method and route | Minimum contract |
|---|---|
| `POST /workers`, `GET /workers/me`, `PATCH /workers/me` | FR-001 profile, verified shift references and language. The server binds identity and limits editable fields. |
| `GET /workers/me/impact?programId=…&periodId=…` | Classification, source references, shift breakdown, pending evidence, calculation revision, totals and optional existing case ID. |
| `GET /sites/{siteId}/impact?periodId=…` | Site-level classification and order reasons for an assigned contractor. Exclude personal and financial fields. |
| `POST /assistance-requests` | Programme, period, calculation revision and idempotency header. Create with `201` or return existing case with `200` and a replay or duplicate indicator. |
| `GET /assistance-requests/{caseId}` | Scoped case snapshot, version, status, revisions, history, receipts and permitted actions. |
| `GET /assistance-requests` | Assigned reviewer queue with status, period, case ID and pagination cursor. Apply scope before search and counts. |
| `POST /assistance-requests/{caseId}/transitions` | Target state, reason, expected version and any required evidence. Support recording uses its dedicated route. |
| `POST /assistance-requests/{caseId}/support` | Provider, external reference, positive amount, receipt date, evidence reference and expected version. Update receipt, total, state and history together. |
| `POST /assistance-requests/{caseId}/corrections` | Selected shift IDs, old evidence revisions, proposed changes, reason and expected version. Return pending correction ID. |
| `POST /assistance-requests/{caseId}/corrections/{correctionId}/decisions` | Verify or reject, evidence reference, reason and expected version. Return the current complete case snapshot. |

Use opaque IDs, canonical `programId` and `periodId`, ISO 8601 timestamps with offset, integer `lossPaise`, `confirmedPaise` and `gapPaise`, explicit currency INR, `caseVersion` and `calculationRevision`. All writes carry an idempotency key. The server computes totals. Never accept a client-supplied balance or actor identity as authoritative.

Errors return a stable code, safe message, optional field errors, retryability and correlation ID. Use `400` for invalid input, `401` for missing or invalid authentication, `403` for forbidden actions, `404` for absent or inaccessible individual records, `409` for conflicts and `503` for temporary unavailability. Use consistent reads for authoritative conflict recovery. A delayed queue index cannot establish a missing case.

### ENG-003 · P0 · Meaningful AWS proof

Use an isolated **Amazon DynamoDB** table with synthetic records for the demonstration. Show the actual transactional creation, read the persisted case and creation event after retry, then read both calculation revisions after the correction. Match the opaque case ID across UI and redacted evidence. A local emulator may aid development but cannot satisfy the AWS proof. If unavailable, mark this gate blocked and label any local rehearsal accurately.

### ENG-004 · P1 · Hosted delivery and CI

Use GitHub Actions to run Maven verification, Vitest and the Vite build on pull requests. Ensure the wrapper runs on Linux, where its current Git mode is `100644`. Gate deployments on passing checks and explicit environment approval. Define Lambda, API Gateway, DynamoDB, permissions, monitoring and retention in SAM. Host the frontend in Amplify. Verify authenticated browser requests, denied anonymous requests, health, logs and recovery from a failed release. Record the deployed revision.

## 6. User experience requirements

### UX-001 · P0 · Mobile worker and reviewer journey

Design for a worker using one hand on a small screen and a coordinator reviewing cases on a phone or desktop. Give each page a title, one clear primary action and a reliable back path. Use **Home**, **My shifts**, **My request** and **Profile** for worker navigation. Use **Assigned cases** and **Case detail** for coordinators. Keep financial figures and next actions ahead of optional detail. Omit decorative charts, badges and empty widgets.

- At 360, 768 and 1280 CSS pixels, keep essential information visible without page-level horizontal scrolling. Stack cards on phones and use a list and detail layout on wider screens. Support 200% text zoom.
- Use body text of at least 16 CSS pixels, touch targets at least 44 × 44 CSS pixels, visible keyboard focus, labelled inputs, logical heading order and text alongside colour and icons. Require contrast of at least 4.5:1 for normal text and 3:1 for large text and essential interface controls. Test against [WCAG 2.2](https://www.w3.org/TR/WCAG22/).
- Offer English and Hindi on the core journey, including labels, reasons, validation, status, retry and confirmation text. Retain the language preference across sessions. Switching language preserves draft input and selected case. Format INR with Indian digit grouping and show paise when non-zero.
- Explain **Estimated loss**, **Confirmed received** and **Still uncovered** in plain words. Show “15 unpaid shifts × ₹800 = ₹12,000” next to the breakdown. After acceptance, explicitly say that receipt has yet to be confirmed.
- Loading shows progress and prevents double taps. Empty states explain what to do next. Field errors stay next to their inputs and receive focus. Announce status changes to assistive technology. On failure, retain safe draft fields in memory, show when data was last confirmed and provide a retry.
- After an uncertain submission, say “We’re checking whether your request was saved.” Check status and reuse the original key. Show success only after server confirmation with the tracking ID. After a conflict, present the updated record before accepting another action.

### UX-002 · P1 · Inclusive review

Review both languages with a fluent reader. Complete the worker and reviewer flows using a keyboard and a screen reader. Test 320 CSS pixels, long Hindi labels and a throttled connection. Require zero blocked steps, clipped amounts or untranslated user-facing status codes. Record defects and repeat failed checks.

## 7. Non-functional requirements

**All values are proposed acceptance targets. No measurements have been taken for this PRD.** Use synthetic fixtures, record the commit, environment, region, data volume, workload, errors and observation window. Report cold and warm timings separately. Never run load tests against real worker data.

| ID | Priority | Quality | Target and verification |
|---|---|---|---|
| NFR-001 | P1 | Performance | With 1,000 synthetic cases and 10 concurrent clients, collect at least 200 calls per critical route. Target warm API p95 ≤ 800 ms for reads and ≤ 1,500 ms for writes, measured from the test client. Report cold starts, failures and timeouts separately. |
| NFR-002 | P0 | Reliability and fault tolerance | Inject a lost response after commit, a disconnect before commit and a temporary database failure. All three recover to a confirmed outcome with no extra case or event after connectivity returns. Limit automatic retries to three with exponential backoff and jitter, then offer manual recovery. Never retry validation or permission failures automatically. |
| NFR-003 | P0 | Scalability under contention | Release 100 ready clients together against the same worker, programme and period in an isolated test environment using different keys. After reconciliation, exactly one persistent case and one case-creation audit event exist. All successful results refer to that ID. Run a separate same-key replay check. |
| NFR-004 | P0 | Consistency | Force transaction cancellation for creation, support and correction. Require zero partial writes, duplicate financial records or mixed calculation revisions. Race two reviewer updates at one version. Exactly one commits and the stale attempt produces no business event. |
| NFR-005 | P1 | Availability | For a hosted rehearsal, probe the health endpoint and a protected synthetic read once per minute for 60 minutes. Target at least 59 successful pairs within five seconds each. Publish the observation window and failures. This does not establish an annual SLA. |
| NFR-006 | P1 | Maintainability | Require the full critical test set to pass on a clean checkout using the wrappers and lockfile. Each rule change includes a fixture, an automated assertion and a reference to the affected requirement. Block merging failing checks. |
| NFR-007 | P1 | Observability | For each tested route, correlate an injected error to a redacted CloudWatch event using the returned request ID. Track latency, errors, conflict counts, retries and confirmed creations. Verify an alert with one controlled failure condition. |
| NFR-008 | P1 | Cost efficiency | Use on-demand capacity for the demo, bounded pagination and a finite log retention window. Require zero table scans on core paths. Record consumed capacity for the rehearsal and compare estimated spend with a team-approved cap before hosting. Inventory and retire temporary resources after use with owner approval. |

Security acceptance is defined in SEC-001–SEC-004. Accessibility acceptance is defined in UX-001 and UX-002. Their targets carry the same release weight as the rows above.

## 8. Security and privacy

### SEC-001 · P0 · Identity, ownership and release gate

Require a known principal on every protected route. Deny by default. Look up the owner, organisation, assignment and action server-side on **every** request, including lists, history, retries and correction endpoints. Never trust browser role selectors or a supplied worker ID. A different worker guessing a case ID gets the same safe response as an unknown ID.

An isolated loopback-only demo may use server-configured synthetic test principals with the same authorisation checks. Disable this mode by default and prevent it from starting in a hosted environment. **Before any public exposure of protected data or operations**, require Cognito sign-in, HTTPS, verified access tokens and server-side authorisation. Validate signature, issuer, audience or client binding, expiry, token use and required scopes. Require administrator MFA. Restrict browser origins to configured applications. Pass missing, expired, wrong-scope, wrong-owner and unassigned-reviewer tests before exposure. See [API Gateway JWT authorisation](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-jwt-authorizer.html).

### SEC-002 · P0 · Data minimisation and safe input

Use synthetic data only. Do not collect real Aadhaar numbers, bank details, medical information, identity documents or sensitive worker records. Use fixture references instead of uploads. Limit reasons to 500 characters and prohibit personal identifiers in notes. Validate required fields, supported enum values, identifier formats, dates, nonnegative integer paise, maximum arithmetic range and cross-field consistency with Bean Validation and domain checks. Reject unrecognised write fields and user-supplied roles, owners or totals.

Use scoped AWS roles with only required table, index and log permissions. Use temporary credentials and managed secret configuration. Never place secrets in Git, browser bundles, recordings or fixtures. Use encrypted transport and storage. Restrict public health output to minimal status. Return safe errors without stack traces or raw database messages. Inspect responses, browser output, logs and demo captures for zero prohibited fields or credentials.

### SEC-003 · P0 · Audit integrity and transaction protection

Keep append-only business events with event ID, case or record ID, pseudonymous actor, role, timestamp, operation ID, action, reason, old and new version and relevant evidence references. Store protected calculation snapshots separately from operational logs. Allow no routine update or delete of history. Restrict access according to section 2.

Enforce durable uniqueness for cases, operation keys and provider receipts. Couple events to business writes atomically. Log denied attempts separately without creating business history. Operational logs allow correlation ID, route template, outcome code, latency and retry count. Exclude names, wages, free text, tokens, keys, request bodies and financial details. Prove replays and rejected transitions leave business event counts unchanged.

### SEC-004 · P1 · Hosted security review

Before broader hosted use, review effective IAM permissions, role assignments, sign-out, session expiry, log retention and credential rotation. Verify denial of unrelated table access and reject test-auth configuration in a hosted build. Record evidence of zero unapproved permissions or exposed credentials. The P0 public authentication gate always applies.

## 9. Product workflows

### 9.1 Complete product workflow

```mermaid
flowchart TD
    A[Verify worker and roster] --> B[Evaluate orders against shifts]
    B --> C[Calculate verified loss]
    C --> D{Positive verified loss?}
    D -->|No| E[Explain exclusions or request evidence]
    E -->|Evidence verified| B
    D -->|Yes| F[Create or retrieve one case]
    F --> G[Assigned coordinator reviews]
    G --> H{Decision}
    H -->|Needs information| I[Worker responds]
    I --> G
    H -->|Declined| J[Explain appeal option]
    H -->|Accepted| K[Await confirmed receipt]
    K --> L[Record support and show gap]
    L --> M[Verify any reported corrections]
    M --> N[Refresh same case and history]
```

### 9.2 Worker journey

```mermaid
flowchart TD
    A[Sign in and choose language] --> B[Confirm profile and shifts]
    B --> C[Inspect estimate and reasons]
    C --> D{Existing case?}
    D -->|Yes| H[Open timeline and next action]
    D -->|No| E{Verified loss?}
    E -->|No| F[Check evidence with contractor]
    F --> B
    E -->|Yes| G[Review and submit once]
    G --> H
    H --> I{What changed?}
    I -->|More information needed| J[Respond on same case]
    I -->|Incorrect pay| K[Report correction]
    I -->|Support confirmed| L[Check receipt and remaining gap]
    J --> H
    K --> H
```

### 9.3 Restriction evaluation

```mermaid
flowchart TD
    A[Load shift and order versions] --> B[Split by effective times and amendments]
    B --> C{Evidence sufficient?}
    C -->|No| D[Pending review with reason]
    C -->|Yes| E{Zone activity category and time match?}
    E -->|No| F[Unaffected with mismatch]
    E -->|Yes| G{All matching intervals exempt?}
    G -->|Yes| H[Exempt with clauses]
    G -->|No| I[Merge non-exempt windows]
    I --> J[Affected with sources and duration]
```

### 9.4 Income-loss calculation

```mermaid
flowchart TD
    A[Choose one verified revision per shift] --> B{Holiday or fully paid?}
    B -->|Yes| C[Exclude with reason]
    B -->|No| D{Cancellation and pay verified?}
    D -->|No| E[Hold for evidence]
    D -->|Yes| F[Intersect cancelled work with merged order windows]
    F --> G{Eligible minutes?}
    G -->|No| C
    G -->|Yes| H[Compute verified shortfall once in paise]
    H --> I[Sum unique losses and retain exclusions]
    C --> I
    E --> I
    I --> J[Subtract confirmed support and floor gap at zero]
    J --> K[Save calculation revision and breakdown]
```

### 9.5 Assistance request lifecycle

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED
    SUBMITTED --> UNDER_REVIEW : Coordinator
    UNDER_REVIEW --> NEEDS_INFORMATION : Coordinator
    NEEDS_INFORMATION --> RESUBMITTED : Worker
    RESUBMITTED --> UNDER_REVIEW : Coordinator
    UNDER_REVIEW --> ACCEPTED : Coordinator
    UNDER_REVIEW --> DECLINED : Coordinator
    DECLINED --> APPEAL_REQUESTED : Worker
    APPEAL_REQUESTED --> UNDER_REVIEW : Independent reviewer
    ACCEPTED --> SUPPORT_RECORDED : Confirmed receipt
    SUPPORT_RECORDED --> CLOSED : Reconciled
    DECLINED --> CLOSED : Worker agrees
    CLOSED --> [*]
```

### 9.6 Duplicate request prevention

```mermaid
flowchart TD
    A[Authenticate and verify owner] --> B{Known operation key?}
    B -->|Yes| C{Same payload?}
    C -->|No| D[Reject key reuse with conflict]
    C -->|Yes| E[Return authorised original result]
    B -->|No| F{Tuple already claimed?}
    F -->|Yes| G[Bind retry key to existing case]
    G --> E
    F -->|No| H{Eligible and current revision?}
    H -->|No| M[Explain failure without a write]
    H -->|Yes| I[Attempt conditional transaction]
    I -->|Committed| J[Return case ID and creation result]
    I -->|Conflict or uncertain| K[Consistent lookup of key and tuple]
    K -->|Found| B
    K -->|Unresolved| L[Bounded backoff then same-key recovery]
```

### 9.7 Correction and recalculation

```mermaid
flowchart TD
    A[Worker reports disputed shifts] --> B[Show pending and keep verified totals]
    B --> C{Reviewer verifies change?}
    C -->|No| D[Record rejection and reason]
    C -->|Yes| E[Re-evaluate affected shifts]
    E --> F[Compute new loss using existing receipts]
    F --> G{Commit revision and audit together?}
    G -->|No| H[Keep prior revision and reload]
    H --> B
    G -->|Yes| J[Show same ID and updated gap with history]
```

## 10. MVP prioritisation

The 20 December deadline makes a narrow, verified path the priority. A marked priority describes planned scope, not current completion. A failed P0 check remains a documented gap. Do not present a fixture, mock, target or rehearsal as a completed integration.

| Priority | Count | Requirement inventory | Release intent |
|---|---:|---|---|
| P0 | 18 | ENG-001–003, FR-001–008, UX-001, NFR-002–004, SEC-001–003 | Essential working demonstration, isolated unless public security checks pass |
| P1 | 9 | FR-010, ENG-004, UX-002, NFR-001, NFR-005–008, SEC-004 | Follow-up paths, hosted delivery, resilience evidence and usability review |
| P2 | 2 | FR-009, FR-011 | Administrator and contractor interfaces |
| P3 | 1 | FR-012 | Validated production expansion |

Count each distinct FR, ENG, UX, NFR or SEC identifier once. TEST identifiers are verification scenarios and do not add scope. A conditional public-release check is binding whenever a public release is contemplated.

### Critical path

1. **Gate A — Reliable baseline.** Pass ENG-001 before feature work. Agree the example payloads, fixture and access rules in ENG-002.
2. **Gate B — One verified estimate.** Mensi builds the restriction and loss engines while Damini builds the same journey using the agreed sample responses. Compare every figure in section 4 before connecting submissions.
3. **Gate C — One persistent case.** Demonstrate the real DynamoDB transaction and owner lookup, including conflict recovery, the lost response and the 100-submission test. Replace the frontend fixture client with the real API.
4. **Gate D — Review and correction.** Complete the authorised reviewer journey, confirm the receipt and verify the revised gap without replacing the case. Test access denial and stale writes.
5. **Gate E — Evidence.** Run TEST-001 end to end, capture the AWS and test evidence, check the submitted branch and rehearse the video. If hosting is unavailable, demonstrate the isolated local application with the real AWS operation. Never expose an unauthenticated public shortcut.

Cut P2 and P3 first. Use prepared synthetic rosters, restrictions and assignments rather than building their management screens. If P1 work competes with P0, retain the P0 controls and report unfinished scope. The exact submission cutoff and available engineering hours remain unconfirmed.

### Assumptions and unresolved decisions

| Topic | Working assumption for the demo | Decision owner and deadline |
|---|---|---|
| Programme and period | One synthetic programme, one canonical period and one case per worker in that pair. No cross-programme allocation rules are implied. | Both confirm IDs, period boundaries and assignment fixture at Gate A. |
| Evidence | Synthetic contractor attestations and a coordinator-verified simulated receipt suffice for the walkthrough. | Both agree evidence fields at Gate A. Real-world evidence, grievance and compensation rules require independent review before any pilot. |
| Pay | One full-rate shift per demo working day, minute-based proration for verified partial cancellations and half-up rounding. | Mensi checks examples with Damini at Gate B. Confirm irregular wage and multi-employer treatment before real use. |
| Pre-case disputes | A worker with no case can flag a roster disagreement to the contractor for reverification. The demo’s in-app correction follows case creation. | Both decide a formal pre-case dispute process before a pilot. |
| Hosting | The minimum demo uses an isolated application and an authorised AWS test table. Hosted access requires Cognito and release checks. | Mensi confirms region, permissions and spending limit before Gate C. Both decide hosting and identity readiness before sharing a URL. |
| Submission | No exact cutoff, video upload rules or judging outcome is assumed. | Both confirm the organiser’s cutoff, time zone and submitted branch before recording. |

## 11. Team responsibilities and handoffs

| Owner | Delivery boundaries | Handoff |
|---|---|---|
| Mensi Borad | Java backend, REST, business rules, DynamoDB keys and transactions, SAM, Lambda, API Gateway, logging and backend tests. Owns `backend/` and `infrastructure/`. | Publish agreed API examples, sample identities, error codes and expected calculations. Provide a runnable packaged build, isolated test evidence and API base URL. |
| Damini Talaviya | React, JSX, Tailwind, responsive screens, worker and NGO dashboards, Axios integration, Vitest and Amplify. Owns `frontend/` and frontend hosting settings. | Build against agreed examples, show loading and conflict states, switch to the live API through the shared client and report mismatches with reproduction steps. |
| Shared | API contract, Cognito integration, integration tests, GitHub reviews, documentation, language review and demonstration video. | Pair on the first real request and last correction. Review changes to shared contracts and verify the submitted branch together. |

Use separate short-lived branches from the agreed development baseline in future implementation. Keep one editor per shared contract change. Mensi proposes schema or status changes with examples. Damini checks UI consequences before merge. Review changes through pull requests, preserve teammates’ edits and record fixture revisions with test results. Avoid parallel edits to shared configuration without an explicit handoff.

## 12. Acceptance criteria and verification

Each row below is one P0 requirement. The story identifies the beneficiary, **Given** states the precondition, **When** describes the action and **Then** is the required observable result. The failure column is mandatory. Dependencies identify prerequisites for verification. Security and consistency rules apply throughout development, including fixture-backed testing.

### 12.1 Baseline and product behaviour

| Requirement and user story | Given / When / Then | Failure behaviour | Owner, dependencies and verification |
|---|---|---|---|
| ENG-001 · As a developer I need a reproducible backend. | **Given** the audited source, **when** the wrapper produces a fresh JAR and the team starts it, **then** the controller is present and both endpoints pass section 5 with the build version. | Block feature work on build, archive, response or version failure. | Mensi · JDK 21 and wrapper · TEST-002 |
| ENG-002 · As a developer I need one contract for both clients. | **Given** the baseline, **when** both developers compare examples, **then** field types, money, statuses, ownership, retry keys and error codes agree. | Hold the affected integration until discrepancies are resolved. | Both · ENG-001 · TEST-003 |
| ENG-003 · As a reviewer I need proof the request persists. | **Given** an isolated AWS table, **when** the application restarts after submission and correction, **then** the same case, creation event and revisions remain readable. | Mark AWS proof blocked if the backing service or records cannot be verified. | Mensi · ENG-002, FR-004, FR-006, authorised test access · TEST-004 |
| FR-001 · As a worker I want my schedule and wage recorded once. | **Given** a new synthetic identity, **when** I save a valid profile twice and return, **then** one profile retains my language, worksite and verified shifts. | Reject invalid wages or site assignments and retain safe fields for correction. | Mensi and Damini · ENG-002, authenticated fixture · TEST-005 |
| FR-002 · As a worker I need to understand which order affected me. | **Given** sites A and B and two orders, **when** evaluation runs, **then** A shows covered windows, B shows exemptions, a different zone is unaffected and unclear evidence is pending. | Never infer closure from AQI or silently count an unresolved interval. | Mensi · FR-001, order fixtures · TEST-006 |
| FR-003 · As a worker I need the exact reason for my loss estimate. | **Given** S01–S15 and the partial example, **when** verified losses are summed, **then** the period gives ₹12,000 and the separate partial fixture gives ₹300. | Exclude paid days, holidays and duplicates. Hold inconsistent evidence with a reason. | Mensi · FR-002 · TEST-007 |
| FR-004 · As a worker I want one trackable case even after retrying. | **Given** a verified loss, **when** I submit repeatedly with the same and new keys, **then** I receive one ID and only one creation event exists. | Reject changed payload reuse, invalid eligibility and unauthorised submissions without new cases. | Mensi and Damini · FR-003, isolated table · TEST-008 |
| FR-005 · As a coordinator I need to distinguish my decision from receipt. | **Given** an assigned case, **when** I review and accept, **then** confirmed support stays zero until a verified ₹5,000 receipt changes the gap to ₹7,000. | Reject stale or invalid transitions. A repeated receipt adds no money. | Mensi and Damini · FR-004 · TEST-009 |
| FR-006 · As a worker I want a mistake corrected without losing history. | **Given** the supported case, **when** a reviewer verifies S14 and S15 as paid, **then** 13 unpaid shifts, ₹10,400 loss, ₹5,000 confirmed and ₹5,400 gap appear under the original ID with both revisions. | A pending, rejected or failed correction leaves prior amounts intact and explains the outcome. | Mensi and Damini · FR-003, FR-005 · TEST-010 |
| FR-007 · As a worker I need my current balance and next action. | **Given** the original and corrected snapshots, **when** I reopen the dashboard, **then** the latest figures, source details, earlier values, status and action agree with the case. | Show unavailable or pending information explicitly. Never show a false zero or another submission action. | Damini · ENG-002, FR-003 to FR-006 · TEST-011 |
| FR-008 · As a coordinator I want to find and act on my assigned cases. | **Given** assigned and unassigned fixtures, **when** I filter, search and decide, **then** only permitted cases appear and counts and history refresh. | A stale view prompts reload. Search cannot reveal unassigned cases. | Damini and Mensi · FR-004 to FR-006 · TEST-012 |

### 12.2 Experience, quality and controls

| Requirement and user story | Given / When / Then | Failure behaviour | Owner, dependencies and verification |
|---|---|---|---|
| UX-001 · As a worker I want readable steps in my language. | **Given** the three target widths, **when** I switch English and Hindi and navigate by keyboard, **then** the complete core flow remains readable and values and drafts persist. | Announce errors and retain safe input. Block success messaging until acknowledgement. | Damini · ENG-002, FR-007 and FR-008 · TEST-013 |
| NFR-002 · As a worker I need a safe recovery path. | **Given** each injected fault in section 7, **when** connectivity returns, **then** the original intent resolves to one case and one creation event within the retry or manual recovery flow. | Stop automatic retries at the cap. Show an uncertain outcome and a safe recovery action. | Both · FR-004 · TEST-014 |
| NFR-003 · As a coordinator I need duplicate protection under load. | **Given** 100 ready submissions for one tuple, **when** released simultaneously, **then** exactly one case and one creation event persist and all recovered IDs agree. | Any extra creation, partial record or unresolved outcome fails the gate. | Mensi · FR-004, isolated DynamoDB test table · TEST-015 |
| NFR-004 · As a reviewer I need changes applied together. | **Given** injected transaction failures and two reviewers at one version, **when** writes compete, **then** cancelled transactions leave no fragments and only one competing update commits. | Return conflict or temporary failure. Reload authoritative state before resubmission. | Mensi · FR-004–006 · TEST-016 |
| SEC-001 · As a worker I need my case kept private. | **Given** another worker, an unassigned reviewer and an anonymous caller, **when** they attempt direct reads or writes, **then** they see no case data and no state changes. | Deny by default and block public access without verified Cognito checks. | Both · ENG-002, role fixtures, Cognito for public access · TEST-017 |
| SEC-002 · As a worker I want only necessary demo data handled. | **Given** invalid, forged or prohibited fields, **when** requests reach the API, **then** validation rejects them and logs, captures and errors contain no sensitive values. | Reject the write, redact details and block release on any disclosure. | Mensi and Damini · ENG-002, isolated role permissions · TEST-018 |
| SEC-003 · As a coordinator I need a trustworthy audit trail. | **Given** creation, support and correction actions, **when** each is replayed, **then** each committed action has one immutable event and no duplicate value. | Reject history mutation. Roll back a business change if its event cannot be stored. | Mensi · FR-004–006 · TEST-019 |

### 12.3 Verification catalogue

Record pass, fail, blocked or not run for each scenario. Attach the commit, environment, fixture version and redacted evidence. The following checks are specifications for future execution.

| ID | Verification method and evidence |
|---|---|
| TEST-001 | Run section 4 from the browser against the packaged backend and isolated AWS store. Capture the original and corrected case, decisions and failure recovery. |
| TEST-002 | Maven verification, archive inventory and HTTP assertions against the packaged process. Capture build and endpoint versions. |
| TEST-003 | Compare backend contract assertions and Vitest client fixtures for the same valid and invalid examples. |
| TEST-004 | Read persisted records after application restart with a scoped AWS identity. Capture redacted case, event and revision references. |
| TEST-005 | Controller and UI tests for repeated registration, invalid fields, shared daily wage allocation, language persistence and ownership. |
| TEST-006 | JUnit table of four classifications, touching time boundaries, one-order-only exemption, amendments, withdrawal and AQI-only input. |
| TEST-007 | JUnit checks with independently calculated paise values for full, partial, retained pay, holiday, duplicate, overlap, rounding and zero duration. |
| TEST-008 | Repository integration test with identical and different keys, changed payload conflict, later replay and distinct programme or period controls. |
| TEST-009 | Service tests with Mockito and persistent receipt checks for each enabled transition, duplicate provider reference and acceptance without payment. |
| TEST-010 | Compare immutable before and after snapshots for approved, replayed and rejected corrections, retrospective wage edits and a revised order. |
| TEST-011 | Vitest and browser assertions for worker totals, pending evidence, empty state, reload failure, history and correction submission. |
| TEST-012 | Vitest and API checks for reviewer scope, queue filters, counts, stale draft recovery and confirmed receipts. |
| TEST-013 | Inspect mobile and desktop layouts, language switching, contrast, touch size, 200% text zoom, focus order and announced status. |
| TEST-014 | Drop the response after commit, disconnect before commit and simulate a temporary database failure. Capture key reuse, retry count and final record count. |
| TEST-015 | Synchronise 100 clients at a barrier, record all outcomes, reconcile conflicts, then read the base table consistently for the exact tuple and creation events. Repeat with one shared key in a fresh isolated fixture. |
| TEST-016 | Force each transaction to cancel and compare all affected items before and after. Race two valid decisions at one version and check one success and one conflict. |
| TEST-017 | Exercise direct IDs, lists, retries, history and mutations across all roles. For hosting, also test absent, expired and improperly scoped tokens and refusal of synthetic authentication. |
| TEST-018 | Submit synthetic invalid values and harmless marker strings. Inspect validation responses, logs, client build, permission scope and redacted captures. |
| TEST-019 | Compare operation keys with event counts and amounts. Attempt history modification through ordinary roles and verify rejection. |

## 13. Success metrics

These measures describe synthetic test runs only. Report counts alongside rates, keep failed attempts visible and label a zero denominator **not measured**. No benchmark, adoption or real-world impact result is claimed.

| Metric | Calculation and evidence | Acceptance target |
|---|---|---|
| Income calculation accuracy | Exact paise matches divided by independently expected fixtures, including revised inputs. Use TEST-007 and TEST-010. | 100% of agreed fixtures |
| Duplicate prevention | Count excess persistent cases and excess creation events per tuple after retries and races. | Zero excess and exactly one of each in TEST-015 |
| Request completion rate | Distinct valid submission intents that receive a confirmed case ID divided by valid intents started. Collapse retries of the same intent. | All scripted valid intents complete after recovery |
| API latency | Record end-to-end milliseconds per route, sort observations and report p50 and p95 with sample size and failures. | NFR-001 targets, with cold calls separated |
| Incorrect allocations | Count receipts assigned to the wrong worker, case, amount or programme, duplicate receipts and accepted-only amounts counted as received. Compare with the fixture ledger. | Zero |
| Network recovery | Fault-injected intents resolved to the correct one case without duplicates divided by injected intents. | All three fault classes recover in TEST-014 |
| End-to-end completion | Count completed mandatory steps divided by planned TEST-001 steps and record any manual data repair. | All steps pass without manual database edits |
| AWS integration evidence | Match UI ID to a committed AWS case, one creation event and both calculation revisions after restart. | Complete redacted evidence set for the demonstrated build |

## 14. Hackathon demonstration

**Target runtime 2 minutes 50 seconds.** Use a prepared synthetic account and preverified shifts. Record real actions and show genuine test output from the same revision. Clearly label simulated evidence and any prerecorded segment.

| Time | Show | Message |
|---|---|---|
| 0:00–0:15 | A worker’s schedule and a winter restriction | A cancelled unpaid shift can affect everyday expenses. Explain the pilot’s limited scope. |
| 0:15–0:40 | Ramesh’s 15 shifts, two overlapping orders and exempt site B | Show how the ₹12,000 estimate was derived and why an overlap is counted once. |
| 0:40–1:05 | Lost submission response, safe retry and second submission | Highlight the retained tracking ID and one creation event. |
| 1:05–1:35 | Assigned review, stale update, acceptance and confirmed receipt | Show ₹0 received at acceptance, then ₹5,000 confirmed and ₹7,000 remaining. |
| 1:35–2:05 | Verify two paid shifts and open history | Show 13 unpaid shifts, ₹10,400 loss, ₹5,400 remaining and the unchanged ID. |
| 2:05–2:30 | Redacted Amazon DynamoDB records and denied cross-worker request | Trace one real transaction and the corrected revision to the UI without exposing credentials. |
| 2:30–2:50 | Automated calculation, retry and 100-client test evidence | Show actual pass or failure counts and close on the worker’s next action. |

**What the engineering decisions demonstrate**

- **Customer focus.** A worker can read the amounts in their own language and challenge a mistake without losing the case.
- **Ownership.** The team verifies the packaged product, preserves earlier decisions and states exactly what was simulated.
- **Problem solving.** Versioned orders and merged intervals distinguish a site restriction from verified lost earnings.
- **Reliability.** Conditional transactions, safe retries and version checks protect the worker when a connection fails or reviewers act concurrently.
- **Technical judgment.** One Spring Boot application and one meaningful AWS write path keep the demonstration small enough to verify. Public exposure waits for authentication.

Ship only what the evidence supports. No selection, employment, financial assistance or real-world outcome is promised.
