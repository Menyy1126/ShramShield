# ShramShield architecture

**Team Menix · 19 December 2026 · Engineering design, pending implementation**

[Product rules](PRD.md) · [Screen behaviour](DESIGN.md) · [Wire contract](API.md) · [Storage and transactions](DATABASE.md) · [Delivery gates](IMPLEMENTATION_PLAN.md)

## 1. System and baseline

A worker can trace a loss estimate to verified unpaid cancellations, ask for assistance once and correct the same case. A coordinator records decisions and evidence of receipt. The system does not disburse money or determine statutory entitlement.

| Verified at the start of planning | Consequence |
|---|---|
| At planning start, `develop` is `aed539b` and matches `origin/develop`; `main` and `origin/main` are `ae2c79b`, and `origin/HEAD` points to `main`. `ARCHITECTURE.md` and `DATABASE.md` were already untracked. | Keep the existing draft content, use `develop` for integration, and review the release branch before submission. |
| [Maven](backend/pom.xml#L9-L73), [wrapper](backend/.mvn/wrapper/maven-wrapper.properties), [entry point](backend/src/main/java/com/menix/backend/BackendApplication.java) and [configuration](backend/src/main/resources/application.yaml) | Java 21, Spring Boot 4.2.1, Maven 3.10.2 via Wrapper, Spring MVC, validation, Actuator, port 8081. Local Java reports 21.0.13.1. |
| [SystemController](backend/src/main/java/com/menix/backend/controller/SystemController.java#L9-L22) reports `1.0.0` against Maven `0.0.1-SNAPSHOT`. The ignored `backend/target/backend-0.0.1-SNAPSHOT.jar` contains `BackendApplication.class` but no `SystemController.class`. [One context test](backend/src/test/java/com/menix/backend/BackendApplicationTests.java) only loads the context. | A fresh packaged run must prove the controller, health and build version. No fresh runtime result is claimed. |
| No tracked frontend files, domain logic, SAM templates or GitHub Actions workflows are present. The `frontend/`, `infrastructure/`, `data/` and `docs/` directories have no implementation files. | Everything below is proposed. No assumption about AWS accounts or other external resources. |

The current branch now includes the P0 case detail, history, worker-list, reviewer-queue, review and receipt routes. They are exercised with a shared, loopback-only demo listener and a process-local repository. This does not establish hosted Cognito authentication, durable storage, or AWS integration.

## 2. Boundaries and decisions

Use one modular monolith. The same services must handle local HTTP and Lambda events. A single transactional boundary avoids distributed coordination between loss, cases and history. A failure can affect all routes, so cap retries, scope access to each operation and measure latency before considering separation.

- A single API origin serves one React application. Financial calculations run once on the server. Client arithmetic would drift across languages and revisions.
- Separate mutable heads from immutable evidence and calculation revisions. This costs extra reads but explains past results and prevents silent overwrites.
- One DynamoDB table per environment supports direct lookups and atomic changes. A sparse reviewer index trades immediate list freshness for cheaper queue reads. Base records decide access and writes.
- Local Spring and real isolated DynamoDB are sufficient for the minimum AWS demonstration. Hosted delivery is a separate gate. No second backend, message broker or automatic payout.

### High-level system

```mermaid
flowchart LR
  W[Worker] --> UI[React application]
  R[Assigned coordinator] --> UI
  UI -->|Sign in| ID[Cognito]
  UI -->|Bearer access token| API[Spring MVC boundary]
  API --> S[Authorised services]
  S --> E[Restriction and loss engines]
  S --> D[Transactional repositories]
  D --> DB[(DynamoDB)]
  API --> L[Safe operational events]
```

## 3. Frontend and local development

Damini owns `frontend/`. Follow DESIGN sections 12–18. React.js with JavaScript/JSX, Vite, Tailwind CSS, React Router, Lucide React, i18next, Vitest and one Axios client. Recharts only for later useful aggregate views. Shell owns session, route and language. Screens own drafts and filters. A case snapshot replaces the previous one atomically. Discard late reads after identity, period or version changes. Localise stable codes, never recompute wages. Hide unsupported actions.

### Local topology

```mermaid
flowchart LR
  B[Local browser] --> V[Vite loopback 5173]
  V -->|API proxy| J[Packaged Spring MVC 8081]
  P[Smoke probes] --> J
  J --> A{Server auth mode}
  A -->|Isolated only| T[Fixed synthetic principal per process]
  A -->|Identity rehearsal| C[Verified Cognito access token]
  J --> D[(Isolated DynamoDB table)]
  V -.->|Contract UI tests only| F[Synthetic API examples]
```

Use Java 21 and the checked-in Maven Wrapper. See M1 for commands. Only after M1 and contract agreement, initialise the JavaScript client, lock compatible Node and dependency versions, proxy `/api/v1` to loopback and test against the packaged build. For separate local personas, use distinct loopback processes and browser profiles with fixed server configuration, distinct ports and one test table. Never switch identity using a request header, query string or role picker. Use scoped temporary AWS credentials outside Git. Local fixtures support UI testing only.

## 4. Backend component model

Keep `com.menix.backend.BackendApplication`. Dependencies flow from controllers through services to pure engines or repositories. Use constructor injection, records for immutable inputs and results, explicit domain names and small concrete classes. Introduce a port only for an actual alternate implementation or testing boundary.

| Relative package | Responsibility |
|---|---|
| `config` | Validated environment properties, reusable SDK v2 client, clock, MVC and CORS configuration |
| `controller` | Preserve SystemController. Bind HTTP, validate DTOs and map responses. No persistence calls. |
| `security` | Verified principal, identity binding, role and resource policy checks. Default deny. |
| `dto` | Explicit request and response records for API.md. Never expose DynamoDB keys. |
| `service` | Own use cases, admission checks, expected versions and transaction composition. `CaseService` currently handles the P0 case lifecycle. |
| `engine` | Pure classification and exact money calculations. No clock, network or identity lookup. |
| `model` | Worksite, shift evidence, order version, calculation, case, receipt and correction invariants |
| `repository` | Key construction, bounded queries, consistent reads and atomic command execution. Keep SDK types here. `DemoShramShieldRepository` is only process-local fixture state; a durable DynamoDB adapter remains pending. |
| `exception` | Translate domain failures with one controller advice plus matching security error handlers |
| `event` | Immutable audit event values written in the same transaction. No asynchronous event bus. |
| `enums` | Closed sets for state, action, reason and classification codes |
| `util` | Only shared, specific helpers such as canonical time or key validation if needed. Avoid a generic helper layer. |

| Module | Minimum responsibility and collaborators | Later |
|---|---|---|
| WorkerService | Bind one profile per subject, load assignments and permitted preferences | Rich enrolment |
| WorksiteService | Resolve assigned site, category, zone and scoped exempt-site evidence | Site management |
| ShiftService | Select verified evidence revisions, detect roster conflicts and supply one consistent calculation input | Contractor editor |
| RestrictionEngine | Evaluate order versions, scope, intervals and exemptions with reasons | Publishing workflow |
| IncomeLossEngine | Produce immutable per-shift lines, exclusions and totals in paise | Additional approved wage models |
| AssistanceService | Resolve programme/period and ownership, create, list, review and record receipts. Enforce API state table. | Appeals and closure |
| CorrectionService | Validate disputes and independent decisions. Invoke engines and publish a versioned replacement atomically. | Broader evidence intake |
| AuditService | Construct one attributable event per change, return redacted history. Repository commits it with the change. | Aggregate audit views |

All eight responsibilities are essential in P0. `WorksiteService` and `ShiftService` can begin as read-only functions over prepared, verified records. Keep initial calculation generation in `ShiftService` and correction orchestration in `CorrectionService`. Persist revision 1 during roster preparation or profile registration, before a read serves it. Never mutate business data from GET. Restriction publishing, broad site administration and aggregate analytics are later scope; prepared versions still feed the P0 engine.

### Worker request sequence

```mermaid
sequenceDiagram
  actor W as Worker
  participant U as W04
  participant A as AssistanceService
  participant D as DynamoDB
  W->>U: Confirm estimate
  U->>A: Submit period, revision and intent key
  A->>D: Check identity and prior outcome
  alt Authorised existing tuple
    A-->>U: 200 original case ID
  else New eligible intent
    A->>D: Guard inputs and atomically create case and event
    D-->>A: Committed
    A-->>U: 201 tracking ID
  end
  opt Response lost
    U->>A: Resolve exact tuple after authentication
    A->>D: Strong claim and case lookup
    A-->>U: Same ID or unresolved
  end
```

## 5. Calculation path

Store instants and use `Asia/Kolkata` for roster dates. Use half-open intervals. Split at effective changes, retain the order ID, version, source and exemption for each segment. A published revision supersedes its own segments only. Resolve conflicting facts as pending. Never infer suspension from AQI. One exempt order does not remove another applicable order.

### Restriction evaluation

```mermaid
flowchart TD
  A[Site and scheduled work] --> B[Get relevant zone and day order versions]
  B --> C[Match time activity and category per segment]
  C --> D{Uncertainty could change result?}
  D -->|Yes| P[Pending review with missing evidence]
  D -->|No| E{Any matching coverage?}
  E -->|No| N[Unaffected with reason]
  E -->|Yes| F{All coverage exempt?}
  F -->|Yes| G[Exempt with clauses]
  F -->|No| H[Affected with merged non-exempt windows]
```

### Income loss calculation

```mermaid
flowchart TD
  A[Unique shift and current evidence] --> B{Holiday or fully paid?}
  B -->|Yes| X[Verified zero and reason]
  B -->|No| C{Sufficient evidence?}
  C -->|No| P[Pending with null loss]
  C -->|Yes| D[Intersect working and cancelled time with order union]
  D --> E{Eligible minutes?}
  E -->|None| X
  E -->|Positive| F[Calculate verified unpaid portion once]
  X --> H[Build immutable lines]
  P --> H
  F --> H
  H --> I[Sum losses and reconcile confirmed receipts]
```

Use a map keyed by shift ID and sets of activity codes. Detect separate IDs describing the same scheduled work or overlapping allocations before summing. Sort and merge k windows in O(k log k), then intersect sorted ranges with a linear sweep. Exclude breaks, worked time and unrelated absence. A disputed verified shift keeps the last verified value until decision.

For a fixed rate, round `shiftPayPaise × eligibleMinutes / scheduledWorkingMinutes` half up once per shift. Use checked integer or BigDecimal intermediates and exact integer outputs. Subtract only pay retained for that cancelled time, or use verified net loss once. Reject inconsistent inputs and nonpositive duration. For irregular pay require verified interval allocations. 480 minutes at 80,000 paise with 240 lost and 10,000 retained gives 30,000 loss. Acceptance adds zero to receipts. Gap is `max(0, estimatedLossPaise − confirmedSupportPaise)`. Flag excess for reconciliation without debt or automatic reversal.

## 6. Database, concurrency and recovery

[DATABASE.md](DATABASE.md) defines atomic units T1–T8. A version check belongs on the write, not just the preceding read. Neither in-memory locks nor frontend button state protect simultaneous Lambda invocations. Require a durable business claim, separate operation key and receipt uniqueness guard.

### Duplicate prevention

```mermaid
flowchart TD
  A[Authorise current actor] --> B{Known operation key?}
  B -->|Different payload| C[409 key conflict]
  B -->|Same payload| D[Return authorised replay]
  B -->|No| E{Existing tuple?}
  E -->|Yes| F[Bind new key and return original ID]
  E -->|No| G[Check eligibility and revision]
  G --> H[Conditional transaction]
  H -->|Success| I[201 one case and creation event]
  H -->|Race or timeout| J[Strong key and tuple lookup]
  J -->|Found| B
  J -->|Unknown| K[Bounded retry or status check]
```

### Correction and recalculation

```mermaid
flowchart TD
  A[Owner reports disputed shift revisions] --> B[Pending on same case]
  B --> C[Assigned independent verifier checks evidence]
  C -->|Reject| D[Record reason and preserve calculation]
  C -->|Verify| E[Re-evaluate period using current receipts]
  E --> F{Atomic version checks pass?}
  F -->|No| G[Show prior snapshot and reload]
  F -->|Yes| H[Publish evidence revision calculation and event together]
  H --> I[Compare original and corrected totals under same ID]
```

## 7. Identity and security boundaries

Use Cognito managed login with a public browser client, authorisation code with PKCE, exact HTTPS callback allowlist, state and nonce checks, and no client secret in Vite. Use prepared synthetic accounts, email sign-in and verified email recovery with authenticator-app MFA for hosted administrators. Disable public privileged enrolment. See [Cognito authorisation](https://docs.aws.amazon.com/cognito/latest/developerguide/authorization-endpoint.html) and [recovery](https://docs.aws.amazon.com/cognito/latest/developerguide/managing-users-passwords.html).

API Gateway HTTP API checks JWT and route scope. Spring Security resource server must also validate signature, issuer, expiry, expected client binding, audience when configured, `token_use=access` and required scope. Use maintained verification libraries. Map issuer and subject to an active server-owned role assignment. Groups must agree where provisioned. Check ownership, site and reviewer assignment at every read, replay and conditional write. [Gateway validation](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-jwt-authorizer.html) and [Cognito verification](https://docs.aws.amazon.com/cognito/latest/developerguide/amazon-cognito-user-pools-using-tokens-verifying-a-jwt.html) define the boundary.

Keep tokens in memory and discard private state on sign-out or subject change. No PII in fixtures, URLs beyond opaque resource IDs or logs. Restrict origins and headers. Configure separate runtime and deployment roles. Limit data operations to required table and index resources. Do not grant runtime scans, table administration or audit deletion. Deny anonymous protected access even if gateway configuration drifts.

## 8. AWS deployment and compatibility decision

**Selected candidate** is Java 21 managed Lambda with AWS Serverless Java Container's Spring Boot 4 module, `com.amazonaws.serverless:aws-serverless-java-container-springboot4`. AWS's [maintained-version matrix](https://github.com/aws/serverless-java-container) maps its 3.x line to Spring Framework 7 / Spring Boot 4; the [Boot 4 guide](https://github.com/aws/serverless-java-container/wiki/Quick-start---Spring-Boot4) documents a `RequestStreamHandler`, proxy streaming and an HTTP API v2 handler factory. That guide currently states testing against Boot 4.0.x. The repository uses Boot 4.2.1, so **the exact dependency version and Boot 4.2.1 compatibility remain an implementation gate**. Pin a published 3.x artifact only after dependency resolution and a packaged handler test. Never substitute the Boot 3 adapter.

| Choice | Planned value and test |
|---|---|
| Event | API Gateway HTTP API Lambda proxy, explicitly `PayloadFormatVersion: 2.0`. Use the default stage without a path rewrite. Check raw path, lower-case headers, query decoding and JSON response status. [Payload format](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-develop-integrations-lambda.html) |
| Handler | Proposed `com.menix.backend.StreamLambdaHandler` implements `RequestStreamHandler`. Its static `SpringBootLambdaContainerHandler` is created with `getHttpApiV2ProxyHandler(BackendApplication.class)` and `handleRequest` delegates the event stream to `proxyStream`. Configure that class as the Lambda handler. No listener port or `MAIN_CLASS` environment variable is needed with this explicit handler. [AWS Boot 4 guide](https://github.com/aws/serverless-java-container/wiki/Quick-start---Spring-Boot4) and [Java handler contract](https://docs.aws.amazon.com/lambda/latest/dg/java-handler.html). |
| Package | Preserve the normal executable Boot JAR with embedded Tomcat for local use. A separate Maven Lambda profile produces a deployment ZIP with the handler and its resolved runtime dependencies. Follow the Boot 4 adapter's shaded-package instructions and exclude embedded Tomcat because the adapter supplies the servlet container; do not run Boot repackage for this artifact. Exclude DevTools. SAM uses the ZIP and `java21`. [AWS Java packaging](https://docs.aws.amazon.com/lambda/latest/dg/java-package.html) and [Java runtimes](https://docs.aws.amazon.com/lambda/latest/dg/lambda-java.html). |
| Gate | Resolve a released 3.x artifact compatible with Boot 4.2.1; inspect dependency convergence, Jakarta servlet/Jackson compatibility, duplicate classes and archive layout. Invoke the actual packaged handler with HTTP API v2 events in SAM local. Exercise startup, status, auth denial, authorised read, validation error, idempotency header and a warm second call. Repeat in an approved isolated hosted environment before public exposure. |

If the Boot 4.2.1 adapter test fails, keep the local demo plus real DynamoDB and mark Lambda as blocked. An alternative for later evaluation is [AWS Lambda Web Adapter](https://github.com/awslabs/aws-lambda-web-adapter) running the executable JAR over HTTP on 8081 with matching adapter and readiness settings. This leaves the MVC application behind an HTTP bridge and adds server startup. Spring Cloud Function's AWS adapter is another option for function-style beans, but it would require changing the MVC request model. Do not deploy both or downgrade Boot silently.

### Hosted topology

```mermaid
flowchart LR
  CI[GitHub Actions checks] -->|Approved release| SAM[AWS SAM]
  SAM --> G[API Gateway HTTP API]
  SAM --> L[Java 21 Lambda]
  SAM --> T[(DynamoDB)]
  CI -->|Approved build| H[Amplify Hosting]
  H --> B[Browser]
  B --> C[Cognito managed login]
  B -->|Access token| G
  G -->|Proxy v2| L
  L --> T
  L --> M[CloudWatch]
  G --> M
```

## 9. Exceptions, operations, resilience and growth

- **Exception handling.** Controllers translate request-binding and Bean Validation failures into the shared `API.md` error body. One `@RestControllerAdvice` maps stable domain exceptions such as `NOT_FOUND`, `FORBIDDEN`, `STALE_VERSION`, `IDEMPOTENCY_CONFLICT` and `DEPENDENCY_UNAVAILABLE`. Spring Security failures use matching entry-point and access-denied handlers. Preserve field paths and safe messages; never expose stack traces, AWS request payloads or SDK messages. Unexpected exceptions return a generic 500 with a generated request ID.
- **Concurrency.** Lambda instances do not share JVM locks. DynamoDB conditional writes and transactions are the authority: permanent tuple claims, operation records, provider-reference guards and expected case/evidence versions. Reads inform a decision; the condition on the write makes it valid. A losing reviewer receives `409 STALE_VERSION` with no event. A duplicate create resolves the claim and returns the original case.
- **Fault tolerance.** Bound SDK calls by the remaining request deadline. Retry only transient throttles/timeouts with capped exponential backoff and jitter; reconcile an uncertain write by strongly reading the operation and business key before retrying with the same idempotency key. Never auto-retry validation, permission or stale-version errors. If the outcome cannot be established, return retryable 503 and keep the client state uncertain.

- **Errors.** Follow API.md's stable codes. Validation, forbidden access, duplicate replays, stale writes and transient failures have different outcomes. Never expose SDK exceptions. Set connect and operation timeouts inside the function deadline with time for reconciliation. Coordinate SDK and application retries. No more than three automatic client retries per intent with backoff and jitter. Retry uncertain writes only with the identical key and payload. Re-read authoritative records before recovery.
- **Production settings.** Require environment, Region, table, issuer, app client, scopes, permitted origins and log level at startup. Reject local test auth outside loopback. Use runtime roles and external secret configuration. INFO default, hidden health details, no public info or debug endpoints. Keep Vite settings public and non-secret.
- **Observability.** Correlate safe request ID, route template, status, duration, retry and conflict counts in CloudWatch. Track committed creations separately from replay responses. Alarm on sustained failures or throttling and verify a controlled alert. Keep protected audit evidence out of logs. Bound retention, concurrency and spend. Measure warm and cold timings separately against PRD section 7.
- **Scale.** Reuse clients, use bounded pages, key queries and per-worker partitions. Single-region writes preserve the uniqueness boundary. Watch hot reviewer partitions and order fan-out. Shard only after measuring concentration. Avoid caches of authorisation or mutable amounts. Keep the service as one modular monolith while a single team owns the MVP; introduce another deployment unit only when a measured scaling or ownership constraint requires it.
- **Future.** P1 covers follow-up transitions, delivery automation and hosted hardening. P2 adds scoped administrator and contractor tools. Before real use, validate policy, language, evidence retention, recovery drills and handling of periods beyond the documented transaction limits.
