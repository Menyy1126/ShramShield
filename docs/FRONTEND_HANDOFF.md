# Frontend handoff for Damini

## Backend availability

### LIVE VERIFIED

The backend was verified from the packaged executable on Mensi's development machine at `http://127.0.0.1:8081`:

- `GET /api/v1/system/status` returns HTTP 200 JSON with `application: "ShramShield"`, `team: "Menix"`, `status: "RUNNING"`, Maven version `0.0.1-SNAPSHOT`, and the existing status message.
- `GET /actuator/health` returns HTTP 200 JSON with `status: "UP"`. Component details are hidden.

This is a loopback URL on Mensi's machine. On Damini's laptop, `localhost` and `127.0.0.1` refer to Damini's own laptop. No network URL for Mensi's machine has been verified or opened. Use local fixtures until the team provides and verifies a reachable development host.

### IMPLEMENTED BUT UNVERIFIED

The backend has a common safe error response for not found, unsupported method, invalid request body/Bean Validation errors, and unexpected server failures. Responses include a server-generated `X-Request-Id`; errors include the same `requestId`. The current running routes do not accept business request bodies, so body validation is foundation for later contract endpoints and is not represented as a live business operation.

### FIXTURE ONLY

Synthetic examples are in [`data/demo`](../data/demo/). They are local development data and are not live API responses, database records, verified worker evidence, or real assistance decisions. See [`API.md` section 9](../API.md) for the approved fixture contract and lifecycle notes.

### PLANNED

Business routes in [`API.md`](../API.md) remain planned: worker profile and impact/shift reads, assistance programme and request workflows, reviewer queue/actions, restrictions, correction flows, and deferred administration/analytics routes. Authentication, business rules, persistence, AWS, and DynamoDB are not connected. Do not infer that a fixture-backed screen can submit or retrieve live business data.

## Contract and data conventions

- Return resource JSON directly; do not add a success wrapper. Paginated list resources use `{ "items": [], "nextCursor": null }`.
- Money is a nonnegative integer count of paise and `currency` is `"INR"`. `80000` paise means INR 800. Display rupees by dividing paise by 100; keep integer paise in API state and calculations. Never calculate or submit a client-owned total.
- The primary demo is worker `W001` (Ramesh), programme `P001`, period `DEC2026`, case `REQ-001`. Its initial calculation is 15 affected unpaid shifts, estimated loss `1200000` paise, confirmed support `500000` paise, and remaining gap `700000` paise. The corrected calculation is 13 shifts, `1040000` paise loss, `500000` paise support, and `540000` paise gap.
- Mutable resources use their contract version and ETag. Send the exact ETag in `If-Match`; do not guess the next version. Every POST/PATCH uses a unique opaque `Idempotency-Key` and retries must preserve the same key and exact request body.
- Send `Accept: application/json` on reads and `Content-Type: application/json` on JSON writes. Future protected business calls send `Authorization: Bearer <access-token>`. Never put tokens or idempotency keys in logs or browser-visible build configuration.
- Errors use `{ "error": { "code", "message", "retryable", "requestId", "fieldErrors?" } }`. `fieldErrors` is omitted when empty. Show the safe message and request ID; do not show internal details. A stale `409` requires refreshing and explicit user confirmation. A write with an unknown network outcome must be recovered or retried with the same idempotency key and payload.

## Authentication and proxy expectations

The system status and health endpoints are public. Business endpoints are not implemented yet; API.md expects an authenticated worker or assigned coordinator as appropriate. Future frontend integration should use the approved Cognito sign-in flow and send its access token as a bearer token. No token issuer, client ID, callback URL, or authenticated backend route is currently configured, so fixture mode must not pretend authentication succeeded.

For local frontend development, keep fixture mode in the frontend and run its dev server on its normal local URL (for example, `http://localhost:5173`). When a reachable backend host is provided, configure a development-server proxy for `/api` and `/actuator` to that host. A proxy target of `127.0.0.1:8081` works only when the frontend dev server and backend are on the same computer. From Damini's laptop it would target her laptop, not Mensi's. Do not expose this loopback service to a network or add a guessed LAN address. The backend currently verifies only the two public endpoints above.

## Start frontend work

1. Read `DESIGN.md` and `API.md`, starting with the API endpoint inventory and section 9 fixtures.
2. Build the screens in the existing frontend project using local fixture data under `data/demo/`. Mark fixture mode clearly in developer-facing UI and keep each fixture's IDs intact.
3. Use the contract field names and integer-paise values as supplied. Render demo values without treating them as live status or allowing client-computed totals to become a request body.
4. For this milestone, implement read-only flows against fixtures. Do not present the planned assistance, correction, review, or authentication flows as working backend calls.
5. Before connecting to a live business route, coordinate with Mensi for an explicitly verified backend host and endpoint availability. Configure a dev-server proxy to that host; remember that `localhost` on your laptop means your laptop.

The fixtures cover the primary calculation and synthetic examples for zero affected shifts, an exempt worksite, overlapping restrictions, a partial unpaid shift, pending verification, duplicate submission, stale reviewer update, declined request, expired session, and retry after an uncertain network response.
