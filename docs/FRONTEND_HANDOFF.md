# Frontend handoff for Damini

## Backend availability

### PREVIOUSLY VERIFIED, CURRENTLY UNAVAILABLE

The packaged executable was previously verified on Mensi's development machine at `http://127.0.0.1:8081`:

- `GET /api/v1/system/status` returns HTTP 200 JSON with `application: "ShramShield"`, `team: "Menix"`, `status: "RUNNING"`, Maven version `0.0.1-SNAPSHOT`, and the existing status message.
- `GET /actuator/health` returns HTTP 200 JSON with `status: "UP"`. Component details are hidden.

During the frontend implementation on 20 December 2026, a fresh connection attempt to `127.0.0.1:8081` failed. The earlier probe is historical evidence only; it does not establish that the service is currently running or that any business route responds. This is a loopback URL on Mensi's machine. On another laptop, `localhost` and `127.0.0.1` refer to that laptop. No network URL for Mensi's machine has been verified or opened.

### IMPLEMENTED BUT UNVERIFIED

The backend source has a common safe error response for not found, unsupported method, invalid request body/Bean Validation errors, and unexpected server failures. Responses include a server-generated `X-Request-Id`; errors include the same `requestId`. The error behavior was not re-verified against a running backend during this frontend task.

### FIXTURE ONLY

Synthetic examples are in [`data/demo`](../data/demo/). They are local development data and are not live API responses, database records, verified worker evidence, or real assistance decisions. See [`API.md` section 9](../API.md) for the approved fixture contract and lifecycle notes.

### SOURCE PRESENT, LIVE BUSINESS API UNVERIFIED

The current source tree includes controllers/services for the P0 worker, programme, impact/shift, assistance request, case/review/receipt, restriction-read and correction routes in [`API.md`](../API.md). Source presence is not proof of a packaged or running service. The UI now calls those endpoints directly and deliberately does not substitute local fixture data after an API failure. No live business endpoint or hosted Cognito flow was verified for this handoff. Deferred administration/analytics endpoints remain out of scope.

## Contract and data conventions

- Return resource JSON directly; do not add a success wrapper. Paginated list resources use `{ "items": [], "nextCursor": null }`.
- Money is a nonnegative integer count of paise and `currency` is `"INR"`. `80000` paise means INR 800. Display rupees by dividing paise by 100; keep integer paise in API state and calculations. Never calculate or submit a client-owned total.
- The primary demo is worker `W001` (Ramesh), programme `P001`, period `DEC2026`, case `REQ-001`. Its initial calculation is 15 affected unpaid shifts, estimated loss `1200000` paise, confirmed support `500000` paise, and remaining gap `700000` paise. The corrected calculation is 13 shifts, `1040000` paise loss, `500000` paise support, and `540000` paise gap.
- Mutable resources use their contract version and ETag. Send the exact ETag in `If-Match`; do not guess the next version. Every POST/PATCH uses a unique opaque `Idempotency-Key` and retries must preserve the same key and exact request body.
- Send `Accept: application/json` on reads and `Content-Type: application/json` on JSON writes. Future protected business calls send `Authorization: Bearer <access-token>`. Never put tokens or idempotency keys in logs or browser-visible build configuration.
- Errors use `{ "error": { "code", "message", "retryable", "requestId", "fieldErrors?" } }`. `fieldErrors` is omitted when empty. Show the safe message and request ID; do not show internal details. A stale `409` requires refreshing and explicit user confirmation. A write with an unknown network outcome must be recovered or retried with the same idempotency key and payload.

## Authentication and proxy expectations

The system status and health endpoints are public. Protected routes use the server's configured identity and scope. No token issuer, client ID or callback URL is configured for a browser sign-in flow. The Axios client supports an in-memory bearer token if a verified hosted auth flow is added; the UI does not provide a role picker or pretend sign-in succeeded.

The Vite server is configured for `127.0.0.1:5173` and proxies `/api` and `/actuator` to `127.0.0.1:8081`. The loopback target works only when frontend and backend run on the same computer. Do not expose the loopback service to a network or add a guessed LAN address. If the backend is offline, protected pages show the API error and request ID instead of fixtures.

## Start frontend work

The React/Vite shell and the landing, worker dashboard/breakdown/request/tracking, coordinator queue/detail/receipt/correction-comparison routes are implemented in `frontend/src/`. The centralized Axios client uses the API v1 paths and integer-paise fields, and writes preserve their request body, idempotency key and ETag while recovering an uncertain outcome. English and Hindi are included. Synthetic records are labelled; they are not used as a fallback for API errors.

Run frontend checks from `frontend/`: `npm run build`, `npm run lint`, and `npm test`. The implementation run passed these commands. It also served the Vite landing page locally. A backend connection probe to `127.0.0.1:8081` failed, so live API integration remains unverified.

The fixtures cover the primary calculation and synthetic examples for zero affected shifts, an exempt worksite, overlapping restrictions, a partial unpaid shift, pending verification, duplicate submission, stale reviewer update, declined request, expired session, and retry after an uncertain network response.
