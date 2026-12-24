<div align="center">
  <h1>ShramShield</h1>
  <p><strong>Protecting livelihoods when work comes to a halt.</strong></p>
  <p>Team Menix · AWS Winter Hacks 2026</p>
  <p>
    <img alt="Java 21" src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white">
    <img alt="Spring Boot 4.2.1" src="https://img.shields.io/badge/Spring%20Boot-4.2.1-6DB33F?logo=springboot&logoColor=white">
    <img alt="React 19" src="https://img.shields.io/badge/React-19-149ECA?logo=react&logoColor=white">
    <img alt="Amazon Corretto 21" src="https://img.shields.io/badge/Amazon%20Corretto-21-232F3E?logo=amazonaws&logoColor=white">
  </p>
</div>

ShramShield helps construction workers understand and track possible lost income when winter pollution restrictions interrupt scheduled work. This repository contains a local, synthetic-data demonstration—not a live benefits service.

## Project overview

Winter construction restrictions can leave India’s daily-wage construction workers uncertain about which shifts were cancelled, what pay is still owed, and whether assistance has actually been received. ShramShield makes those records easier to follow: workers can review shift evidence, see an income-loss estimate in rupees, submit one assistance request, track coordinator decisions, and report a payment correction. An NGO coordinator reviews the same case, records assistance only after receipt evidence, and verifies corrections that create a new calculation revision while preserving the original case ID. The demo uses a React/Vite client and Java 21/Spring Boot API. It runs locally on loopback; current case state is in memory, not persisted to AWS.

## Problem statement

Construction restrictions introduced during periods of winter air pollution can prevent work at affected sites. Daily-wage workers may then face uncertainty about cancelled shifts and expected wages. Paper or message-based records can be hard to reconcile, duplicate assistance applications can be difficult to spot, and workers may not know whether a coordinator accepted a request or verified a receipt. Incorrect payment records need a transparent correction path. Small-screen use and language barriers can further limit access.

These are the problems the demo is designed to explore, not measured findings. It includes no beneficiary statistics, real financial impact totals, government or NGO partnership, or legal eligibility decision. For background on the policy context and the limits of interpreting restriction orders, see the official sources linked from [PRD.md](PRD.md).

## Solution and key features

1. A worker reviews a synthetic past-period impact summary and the shifts behind it.
2. The worker submits an assistance request for the selected programme and period.
3. The coordinator finds that same case in a separate, loopback-only workspace, starts review, and records a decision.
4. Acceptance is distinct from receipt. A coordinator records assistance only when synthetic receipt evidence is provided.
5. The worker can report subsequently paid shifts. A coordinator verifies the correction, creating a new calculation revision without replacing the original case.

| Feature | User benefit | Implementation status |
|---|---|---|
| Restriction assessment | See which synthetic restriction rules apply to each shift | Implemented for the bundled demo fixtures; not connected to official live orders |
| Income-loss calculation | Trace estimates to cancelled work and payment evidence | Implemented in the Java business engine; integer paise |
| Overlap and partial-shift handling | Avoid counting overlapping restricted minutes twice and prorate eligible time | Implemented and covered by backend tests |
| Assistance request and duplicate handling | Track one case for a worker/programme/period and safely replay a request | Implemented in the local demo process; not durable across restarts |
| Coordinator review | Review the same case using coordinator-authorised routes | Implemented on the second loopback connector |
| Receipt confirmation | Separate a decision from verified assistance received | Implemented with synthetic receipt details; no payment is made |
| Correction and recalculation | Preserve the earlier calculation while comparing a verified revision | Implemented and verified for the synthetic S14/S15 scenario |
| Case event history | Follow submissions, review and correction activity | Implemented in process memory; not durable audit storage |
| English and Hindi interface | Use the core screens in either language | Implemented; translation quality has not had external review |
| Hosted identity, live restriction feeds, persistent AWS storage | Support production use | Planned; not implemented |

## Application screenshots

These are browser screenshots of the running local application with synthetic data.

| Landing page | Worker dashboard |
|---|---|
| ![ShramShield landing page](docs/images/landing.png) | ![Worker dashboard](docs/images/worker-dashboard.png) |

| Income breakdown | Assistance tracking |
|---|---|
| ![Worker income breakdown](docs/images/income-breakdown.png) | ![Assistance tracking](docs/images/assistance-tracking.png) |

| Coordinator dashboard | Correction comparison |
|---|---|
| ![Coordinator dashboard](docs/images/coordinator-dashboard.png) | ![Before and after correction comparison](docs/images/correction-comparison.png) |

## System architecture

### Implemented local architecture

```mermaid
flowchart LR
  Browser[Browser]
  React[React 19 and Vite]
  WorkerProxy[Vite /api proxy]
  ReviewerProxy[Vite /reviewer-api proxy]
  WorkerPort[Spring Boot loopback port 8081]
  ReviewerPort[Spring Boot loopback port 8082]
  Controllers[REST controllers]
  Services[Authorised application services]
  Engines[Restriction and income-loss engines]
  Repository[DemoShramShieldRepository]
  Fixtures[(Synthetic JSON fixtures)]
  Corretto[Amazon Corretto 21 runtime]

  Browser --> React
  React --> WorkerProxy --> WorkerPort
  React --> ReviewerProxy --> ReviewerPort
  WorkerPort --> Controllers
  ReviewerPort --> Controllers
  Controllers --> Services --> Engines
  Services --> Repository
  Repository --> Fixtures
  Corretto -. runs .-> WorkerPort
  Corretto -. runs .-> ReviewerPort
```

Both backend connectors belong to one Spring Boot application and use the same in-memory repository. In the demo profile, the server binds to `127.0.0.1`; it rejects non-loopback principals. The coordinator identity is selected by the local listener port, not by a client-supplied role or worker header. The repository loads synthetic fixtures and keeps case changes in Java process memory.

### Proposed production architecture — not deployed

```mermaid
flowchart LR
  Client[React client] --> Identity[Amazon Cognito]
  Client --> Gateway[Amazon API Gateway]
  Gateway --> Lambda[Spring application on AWS Lambda]
  Lambda --> DynamoDB[(Amazon DynamoDB)]
  Lambda --> Logs[Amazon CloudWatch]
```

This is a future direction, not the current runtime. Cognito, API Gateway, Lambda, CloudWatch integration, and cloud DynamoDB persistence have not been implemented or deployed.

### Business workflow

```mermaid
flowchart TD
  Worker[Worker] --> Assess[Assess restriction evidence]
  Assess --> Calculate[Calculate verified income loss]
  Calculate --> Submit[Submit assistance request]
  Submit --> Duplicate{Existing worker/programme/period case?}
  Duplicate -->|Yes| Existing[Return existing case]
  Duplicate -->|No| Queue[Add case to coordinator queue]
  Existing --> Queue
  Queue --> Review[Coordinator reviews]
  Review --> Accepted{Accepted?}
  Accepted -->|No| Decision[Record current decision]
  Accepted -->|Yes| Receipt{Receipt verified and recorded?}
  Receipt -->|No| NoReceipt[Keep confirmed assistance unchanged]
  Receipt -->|Yes| Support[Update confirmed assistance]
  NoReceipt --> Gap[Show remaining income gap]
  Support --> Gap
  Gap --> Correction{Worker reports payment correction?}
  Correction -->|No| Done[Keep current calculation]
  Correction -->|Yes| Verify[Coordinator verifies correction]
  Verify --> Recalculate[Create a new calculation revision]
  Recalculate --> Done
```

## Engineering highlights

| Concern | Implemented approach | Reason and current limit |
|---|---|---|
| Restriction intervals | Half-open intervals are sorted and merged; overlapping and adjacent windows are coalesced. Merge is `O(n log n)` time and `O(n)` auxiliary/output space. | The union is intersected with cancelled shift time so the same minute is counted once. This operates on verified synthetic inputs, not live order feeds. |
| Intersection and subtraction | Merged lists are walked with two pointers after sorting; intersection/subtraction take `O(n log n + m log m)` including normalization and `O(n + m)` space. | Keeps the calculation deterministic and avoids per-minute expansion. |
| Money and prorating | Backend totals are integer paise. Wage prorating uses exact rational arithmetic and `BigInteger`, with half-up rounding after summing segments. Frontend rupee strings are parsed into paise using integer-string arithmetic. | Avoids binary floating-point currency rounding. The frontend displays rupees; the API accepts integer paise. |
| Idempotency | A keyed request stores a SHA-256 fingerprint over actor, route, ETag and body; same-key/same-request replays the prior result. | Prevents duplicate effects within this JVM process. The registry is in memory, not a durable or distributed idempotency store. |
| Versions and ETags | Case and correction writes require the current `If-Match`; stale case versions return `409`. | Prevents stale updates in the running process. It is not a cross-instance concurrency guarantee. |
| Duplicate cases and receipts | The repository checks the worker/programme/period tuple and provider/reference before adding records. | The demonstration protects its in-memory state, not concurrent writers across backend instances or restarts. |
| Audit and role checks | Service transitions append case events and check worker ownership or coordinator scope; the demo principal checks loopback source and listener port. | Events and synthetic identity are process-local. There is no hosted authentication or durable audit log. |
| Layering | Controllers bind HTTP and services coordinate authorised use cases; restriction and income engines contain calculation logic; the repository owns fixture-backed state. | The AWS SDK dependency is present, but there is no DynamoDB repository adapter. |

## Verified synthetic scenario

The following values were obtained from the live local API and browser flow. All records are invented.

| Metric | Original | Corrected |
|---|---:|---:|
| Daily wage | ₹800 | ₹800 |
| Restriction-affected shifts | 15 | 15 |
| Verified unpaid shifts | 15 | 13 |
| Estimated income loss | ₹12,000 | ₹10,400 |
| Confirmed assistance | ₹5,000 | ₹5,000 |
| Remaining income gap | ₹7,000 | ₹5,400 |

S14 and S15 each had ₹800 of subsequently confirmed pay. Their ₹1,600 total reduces the estimate from ₹12,000 to ₹10,400; the ₹5,000 assistance receipt does not change. Both calculation revisions remain readable, and the original case ID remains `REQ-001`.

## Technology stack

| Layer | Technology | Purpose |
|---|---|---|
| Frontend | React 19.3.1, JavaScript/JSX, React Router 7.18.8 | Worker and coordinator screens |
| Frontend tooling | Vite 7.3.8, Tailwind CSS 4.3.5, Axios 1.22.0 | Development server, styles and HTTP clients |
| Language support | i18next 25.10.10, react-i18next 16.6.6 | English and Hindi interface text |
| Backend | Java 21, Spring Boot 4.2.1, Spring MVC | REST API and application services |
| AWS-related dependency | AWS SDK for Java v2 DynamoDB 2.61.4 | Present in Maven dependencies; not currently used by a repository adapter |
| Demo runtime | Amazon Corretto 21.0.13.1.2 | Verified local Java runtime used to package, test and run the demo |
| Backend tests | JUnit via `spring-boot-starter-test` | Unit and Spring integration tests |
| Frontend tests | Vitest 4.1.12, Testing Library 16.3.3, jsdom 27.4.0 | React regression tests |
| Build tools | Maven Wrapper 3.10.2, Node.js 26.15.1, npm 11.21.3 | Reproducible project builds in the verified environment |

## AWS integration

| Technology | Current use | Reproduction / limitation |
|---|---|---|
| Amazon Corretto 21 | Used as a user-local, process-local JDK. The Corretto 21.0.13.1.2 archive was downloaded from Amazon’s official endpoint and matched its published SHA-256. Backend verification and the running packaged app used this JDK. | Install from the [official Corretto downloads page](https://docs.aws.amazon.com/corretto/latest/corretto-21-ug/downloads-list.html). `start-demo.ps1` prefers an available Corretto 21 and does not change machine-wide Java settings. |
| AWS SDK for Java v2 | DynamoDB 2.61.4 is declared in `backend/pom.xml`. | A dependency is not a working integration: application code does not currently call DynamoDB. |
| DynamoDB Local | A local distribution exists in the ignored `.dynamodb-local/` directory. | The application does not connect to it. Case, receipt, correction, idempotency and audit state are in process memory. |
| Amazon DynamoDB cloud | Not used. | No cloud table, AWS credentials, paid resource or deployment is claimed. |
| AWS SAM, Lambda, Cognito, API Gateway | Not implemented in this repository. | Shown only as possible future production work; no deployed infrastructure is claimed. |

## Project structure

```text
ShramShield/
├── backend/
│   ├── src/main/java/com/menix/backend/
│   │   ├── config/ controller/ dto/ engine/ enums/
│   │   ├── exception/ model/ repository/ service/
│   ├── src/test/java/com/menix/backend/
│   ├── .mvn/wrapper/
│   └── pom.xml
├── data/demo/                 # Synthetic JSON fixtures
├── docs/
│   ├── images/                # Captured local application screens
│   ├── DEMO-SCRIPT.md
│   └── SUBMISSION.md
├── frontend/
│   ├── src/                   # React pages, API clients, translations and tests
│   ├── package.json
│   └── package-lock.json
├── API.md
├── ARCHITECTURE.md
├── DATABASE.md
├── DESIGN.md
├── PRD.md
├── start-demo.ps1
└── stop-demo.ps1
```

## Getting started on Windows

### Prerequisites

- Java 21 JDK (Amazon Corretto 21 is preferred by the demo script)
- Node.js and npm
- Windows PowerShell
- Git
- Network access on first dependency installation

The Maven Wrapper is checked in; a separate Maven install is not required. DynamoDB Local, AWS CLI, AWS credentials, Docker, and cloud resources are not required to run this demo.

### Clone and start

```powershell
git clone --branch feature/mensi-backend https://github.com/Menyy1126/ShramShield.git
Set-Location .\ShramShield
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-demo.ps1
```

The execution-policy option applies to that PowerShell process only; it does not change a machine-wide policy. The script checks Java, Node/npm and ports `8081`, `8082` and `5173`; it builds the backend if needed, starts one shared demo backend and the Vite frontend, checks readiness, probes both role routes, and opens the browser. It never terminates processes it did not start. Logs and its process record are kept under the current user’s local application data.

To stop only the processes recorded by the demo script:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\stop-demo.ps1
```

### Manual startup

Backend, from the repository root:

```powershell
Set-Location .\backend
.\mvnw.cmd clean verify
java -Xms128m -Xmx512m -jar .\target\backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo --shramshield.demo.shared=true --shramshield.demo.fresh=true
```

Frontend, in a second terminal from the repository root:

```powershell
Set-Location .\frontend
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1
```

If Corretto is installed in a non-standard location, set `JAVA_HOME` and prepend its `bin` directory to `PATH` in that terminal before running Maven or Java. This is a process-local setting.

| Service | Address |
|---|---|
| Frontend | <http://127.0.0.1:5173/> |
| Worker API | <http://127.0.0.1:8081/api/v1> |
| Coordinator API | <http://127.0.0.1:8082/api/v1> |
| Health | <http://127.0.0.1:8081/actuator/health> |

The Vite `/api` path forwards to port 8081. `/reviewer-api` is rewritten to `/api` and forwarded to port 8082. Both listeners share one process and repository. The demo profile starts with fresh in-memory case state; restarting it resets the case workflow.

### Troubleshooting

- **A port is already in use:** close the application that owns that port yourself, then rerun the script. The script deliberately does not stop it.
- **Java 21 is not detected:** install a JDK 21, or set process-local `JAVA_HOME` to its installation directory.
- **Frontend dependencies are missing:** run `npm.cmd ci` from `frontend/`.
- **Backend build fails:** from `backend/`, run `.\mvnw.cmd clean verify` and inspect the first compilation or test failure.
- **The service is not ready:** inspect the backend and frontend logs under `%LOCALAPPDATA%\ShramShield\logs`.

## Worker and coordinator walkthrough

1. Open the worker dashboard and confirm the synthetic original estimate: 15 affected/unpaid shifts, ₹12,000 estimated loss, ₹0 confirmed assistance.
2. Open **Request support** and submit the `P001` / `DEC2026` request. The API returns the same case on a same-key retry.
3. Switch to **Coordinator demo**. Open the matching case, start review, then accept it. Acceptance alone leaves confirmed assistance at ₹0.
4. Record a ₹5,000 receipt using the receipt form. The remaining gap becomes ₹7,000.
5. Return to the worker view and report S14 and S15 as paid, entering `800` for each shift. The UI converts rupees to integer paise before submitting.
6. Switch to the coordinator view, open the pending correction, and verify it. The comparison shows ₹12,000 → ₹10,400 estimated loss and ₹7,000 → ₹5,400 remaining gap; the ₹5,000 receipt and case ID remain unchanged.

For a timed narration, use [docs/DEMO-SCRIPT.md](docs/DEMO-SCRIPT.md).

## REST API reference

Protected demo requests are synthetic and local. Worker APIs are sent to port 8081; coordinator APIs to port 8082. In hosted use, real identity must come from verified credentials; the local port-based principal is not production authentication. Detailed request, response and error contracts are in [API.md](API.md).

| Method | Endpoint | Purpose | Required role |
|---|---|---|---|
| GET | `/api/v1/system/status` | Minimal application status | Public |
| GET | `/api/v1/me` | Read worker profile | Worker |
| POST / PATCH | `/api/v1/me` | Create profile / update permitted preferences | Worker |
| GET | `/api/v1/me/impact` | Read a programme-period calculation | Worker |
| GET | `/api/v1/me/shifts` | Read scoped shifts and calculation lines | Worker |
| GET | `/api/v1/assistance-programmes` | List programme periods | Worker |
| POST | `/api/v1/assistance-requests` | Submit or replay an assistance request | Worker |
| GET | `/api/v1/me/assistance-requests` | List own cases | Worker |
| GET | `/api/v1/assistance-requests/{id}` | Read an authorised case | Owner or assigned coordinator |
| GET | `/api/v1/assistance-requests/{id}/history` | Read case history | Owner or assigned coordinator |
| GET | `/api/v1/reviewer/requests` | Read assigned review queue | Coordinator |
| PATCH | `/api/v1/assistance-requests/{id}/review` | Start review or record a decision | Assigned coordinator |
| POST | `/api/v1/assistance-requests/{id}/receipts` | Record a verified assistance receipt | Assigned coordinator |
| POST | `/api/v1/me/corrections` | Report a correction to an owned case | Worker |
| GET | `/api/v1/corrections/{id}` | Read an authorised correction | Owner or assigned coordinator |
| PATCH | `/api/v1/corrections/{id}/review` | Verify or reject a correction | Assigned coordinator |
| GET | `/api/v1/restrictions` | Read applicable restriction evidence | Scoped worker/site actor |
| GET | `/actuator/health` | Minimal health check | Public |

<details>
<summary>Sanitised request and response examples</summary>

Income assessment (`GET /api/v1/me/impact?programId=P001&periodId=DEC2026`):

```json
{
  "programId": "P001",
  "periodId": "DEC2026",
  "calculationRevision": 1,
  "restrictionAffectedShifts": 15,
  "verifiedUnpaidShifts": 15,
  "estimatedLossPaise": 1200000,
  "confirmedSupportPaise": 0,
  "remainingGapPaise": 1200000,
  "currency": "INR"
}
```

Assistance submission (`POST /api/v1/assistance-requests`):

```http
Idempotency-Key: <one-key-per-submit-intent>
Content-Type: application/json
```

```json
{"programId":"P001","periodId":"DEC2026","calculationRevision":1}
```

```json
{"resolution":"CREATED","caseId":"REQ-001","status":"SUBMITTED","caseVersion":1,"calculationRevision":1,"estimatedLossPaise":1200000,"confirmedSupportPaise":0,"remainingGapPaise":1200000,"currency":"INR"}
```

Review (`PATCH /api/v1/assistance-requests/REQ-001/review`):

```http
If-Match: "case-1"
Idempotency-Key: <one-key-per-review-action>
```

```json
{"action":"START_REVIEW","reason":"Synthetic evidence reviewed.","evidenceRef":"SIM-REVIEW-001"}
```

Receipt (`POST /api/v1/assistance-requests/REQ-001/receipts`):

```json
{"providerId":"NGO1","providerReference":"DEMO-5000-DEC26","amountPaise":500000,"receivedOn":"2026-12-20","evidenceRef":"SIM-RECEIPT-001"}
```

Correction report (`POST /api/v1/me/corrections`):

```json
{
  "caseId":"REQ-001",
  "programId":"P001",
  "periodId":"DEC2026",
  "reason":"Synthetic report: S14 and S15 were subsequently paid.",
  "changes":[
    {"shiftId":"S14","expectedEvidenceVersion":1,"changeType":"PAYMENT_STATUS","proposed":{"payStatus":"PAID","retainedPayPaise":80000}},
    {"shiftId":"S15","expectedEvidenceVersion":1,"changeType":"PAYMENT_STATUS","proposed":{"payStatus":"PAID","retainedPayPaise":80000}}
  ]
}
```

Correction review (`PATCH /api/v1/corrections/COR-001/review`) requires a correction ETag, idempotency key and the current `expectedCaseVersion`. API money fields are integer paise; the React receipt and correction forms accept rupees and convert them before submission. Never treat these synthetic payloads as evidence of actual payment.

</details>

## Testing and verification

Verified for this implementation:

| Check | Result |
|---|---|
| Backend `.\mvnw.cmd clean verify` | Pass: 48 tests, 0 failures, 0 errors, 0 skipped; run with Amazon Corretto 21 |
| Frontend `npm.cmd ci` | Pass; npm reported 1 moderate dependency advisory and an install-script approval warning |
| Frontend `npm.cmd run lint` | Pass |
| Frontend `npm.cmd run test` | Pass: 13 tests |
| Frontend `npm.cmd run build` | Pass |
| Browser routes | 12 worker/coordinator routes loaded against the live local app; no console errors or failed network requests observed |
| Mobile layout | Checked at 360 CSS px across the same route set; no horizontal overflow after the header adjustment |
| Worker/coordinator workflow | Verified in the browser: request creation, shared queue, review, acceptance without receipt, ₹5,000 receipt, S14/S15 correction, approved recalculation and preserved case ID |

The 100-concurrent-submission test was not run. The API workflow used the in-memory demo repository; it does not prove DynamoDB persistence or cross-instance concurrency.

Reproduce the automated checks:

```powershell
Set-Location .\backend
.\mvnw.cmd clean verify
Set-Location ..\frontend
npm.cmd ci
npm.cmd run lint
npm.cmd run test -- --run
npm.cmd run build
```

## Security and privacy

- All included people, orders, wages, shifts, assistance and receipt data are synthetic. Do not enter real worker information.
- Demo backend listeners bind to loopback. Demo principals reject non-loopback requests and derive worker/coordinator scope from the listener port.
- The browser does not send role or worker identity headers. This synthetic principal is a local demonstration mechanism, not authentication.
- Backend request DTOs validate input; services apply role, ownership, assignment, allowed-action, version and evidence checks.
- Amounts and versions are validated server-side; client-calculated totals are not accepted as financial truth.
- Do not commit credentials, AWS profiles, real beneficiary records or private configuration. No AWS credentials are required by the local demo.
- There is no hosted Cognito authentication, durable audit store or production threat-model review.

## Design decisions and trade-offs

- **Java 21 and Spring Boot:** the current backend build targets Java 21 and Spring Boot 4.2.1. The application was verified on Amazon Corretto 21.
- **React with JavaScript:** follows the existing Vite/React codebase without adding a second UI or state framework.
- **Integer paise:** API and business logic use integer paise to keep financial arithmetic deterministic.
- **Modular monolith:** controllers, services, calculation engines and repository boundary remain in one application, making the local demo easy to run and validate.
- **Idempotency and ETags:** reduce duplicate work and reject stale edits within the current process; persistent atomic guarantees require a database-backed implementation.
- **Synthetic data:** enables a reproducible scenario without exposing real people or implying an official programme.

## Current limitations and roadmap

**Current limitations:** case state, receipts, corrections, idempotency records and audit history are in memory and reset on restart. AWS SDK DynamoDB dependency is present, but no DynamoDB adapter is implemented. No Cognito authentication, live official restriction feed, production NGO integration, payment transfer, AWS deployment or verified distributed concurrency test exists. The demo uses fixed synthetic identities. There is no `LICENSE` file, so no reuse terms are declared by this repository.

**Possible future work:** implement the documented DynamoDB access patterns and conditional transactions; add verified Cognito authentication and assignment bindings; source official restriction data with versioned provenance; deploy through an independently validated AWS architecture; broaden language support; test offline recovery; and validate NGO workflows with consent and privacy safeguards.

## Team, acknowledgements and disclosure

- **Team:** Menix
- **Event:** AWS Winter Hacks 2026
- **Implementation lead:** Mensi Borad
- **AI tools:** ChatGPT and OpenAI Codex were used by the team for planning, implementation assistance, debugging, review and testing assistance. This implementation session also used Copilot SDK in VS Code. Human review and the checks above remain necessary; AI assistance is not evidence that a feature is secure or production-ready.

See [docs/SUBMISSION.md](docs/SUBMISSION.md) for a concise submission summary.
