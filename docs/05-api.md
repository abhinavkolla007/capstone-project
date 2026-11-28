# Implemented REST APIs

Base path: `http://localhost:8081/api` directly, or `http://localhost:5173/api` via
the dashboard proxy. All routes except registration/login/status and health require
`Authorization: Bearer <token>`. UUID identifiers come from API responses.

**Read** below means ADMIN/SRE or an assigned DEVELOPER. Write endpoints check the
current stored account role, not a client-supplied role. Invisible services return
404. User passwords/hashes are never returned.

| Method | Route | Permission / result |
|---|---|---|
| GET | `/platform/status` | Public; application metadata and `RELIABILITY_PLATFORM` |
| POST | `/auth/register` | Public; `{email,password}` creates DEVELOPER, 201 |
| POST | `/auth/login` | Public; `{email,password}` returns `accessToken`, `expiresIn`, `user` |
| GET | `/auth/me` | Signed-in user projection |
| GET | `/users` | ADMIN; user IDs/emails/roles |
| PUT | `/users/{id}/role` | ADMIN; `{role}`; own-role changes rejected |
| GET | `/services` | Read; visible service projections including latest telemetry and availability target |
| POST | `/services` | ADMIN; `{name,metricName,environment,description}`, 201 |
| GET | `/services/{id}` | Read; one service |
| PUT | `/services/{id}/assignments/{userId}` | ADMIN; grant service visibility |
| DELETE | `/services/{id}/assignments/{userId}` | ADMIN; revoke visibility |
| GET | `/services/{id}/policy` | Read; historical margins, minimum data and burn thresholds |
| PUT | `/services/{id}/policy` | ADMIN; validated policy fields |
| GET | `/dashboard/summary` | Read; counts and request-weighted availability across visible fresh services |
| GET | `/telemetry/services` | Alias for visible service projections |
| GET | `/telemetry/{id}` | Read; latest metric or null |
| GET | `/telemetry/{id}/history?hours=24` | Read; 1–840 hours, downsampled to about 1,000 chart points |
| GET | `/sli/{id}` | Read; latest persisted evaluation, including latency success when configured |
| POST | `/sli/calculate/{id}` | ADMIN/SRE; evaluate latest metric if not already evaluated |
| GET | `/slo/{id}` | Read; objective/proposal history |
| POST | `/slo/generate/{id}` | ADMIN/SRE; `{historyDays:7|15|30,kind:"AVAILABILITY"|"LATENCY",useReviewBaseline:false}`; 201 |
| PUT | `/slo/{serviceId}/{sloId}/approve` | ADMIN/SRE; activates proposal and retires previous target of same kind |
| GET | `/error-budget/{id}?sloId=` | Read; per-active-objective request budgets with observed coverage/quality |
| GET | `/burn-rate/{id}?sloId=` | Same objective budget projection with five-minute burn |
| GET | `/alerts` | Read; newest 200 visible alerts |
| GET | `/alerts/{id}` | Read; evidence/lifecycle |
| PUT | `/alerts/{id}/acknowledge` | ADMIN/SRE; idempotent acknowledgment; resolved alerts return 409 |
| GET | `/incidents` | Read; up to 200 visible episodes |
| GET | `/incidents/{id}` | Read; incident projection |
| GET | `/recommendations/{serviceId}` | Read; newest 100 advisory recommendations |
| PUT | `/recommendations/{id}/review` | ADMIN/SRE; `{status:"ACCEPTED"|"DISMISSED"}` |
| POST | `/demo/services/{id}/fault` | ADMIN/SRE, demo enabled; `{mode}` with automatic five-minute reset |
| GET | `/cloud-resources?serviceId=` | Read; registered resource inventory |
| POST | `/cloud-resources` | ADMIN; `{serviceId,instanceId,region}` registers optional EC2 mapping |
| GET | `/cloud-resources/{id}/cpu` | Read; optional AWS CPU history, 503 if AWS access unavailable |

Policy body:

```json
{"historyDays":30,"safetyMargin":0.05,"warningBurn":2,"criticalBurn":6,"minRequests":100,"minCoverage":80,"recoveryStreak":3}
```

Fault modes: `normal`, `errors`, `latency`, `database`, `cpu`, `memory`. Review
services modify synthetic scenarios; live controls are restricted to the three
bundled demo service names. They cannot target arbitrary URLs.

`useReviewBaseline:true` is an explicit demonstration option for the matching live
service. The proposal's `trainingSource` remains `DEMO` and its explanation states
that it is not production-calibrated. No review dataset exists when demo seeding
is disabled on a fresh database. Availability and latency targets are independently
approved. Latency target fractions are 95%; generated histogram thresholds vary
with historical latency and available bucket boundaries.

## Demo services (internal network)

The shared demonstration implementation exposes `GET /api/users`,
`POST /api/orders` with `{item,quantity}`, and `POST /api/payments` with
`{orderId,amount}`. The load generator exercises the appropriate endpoint on each
independent process. These are synthetic business operations.

`PUT /internal/demo/faults` requires `X-Demo-Token` and demo mode. Its route is not
publicly published by Compose. Backend forwarding supplies the token internally.

## Errors and data quality

Errors use RFC-style `application/problem+json` with status/title/detail; controller
errors also include a timestamp. Expected statuses include 400 invalid input,
401 missing/invalid authentication, 403 forbidden operation, 404 absent/invisible
resource, 409 conflicting transition/constraint, 422 insufficient training data,
429 login throttling and 503 unavailable optional cloud dependency. Health lives
outside `/api` at `/actuator/health`, `/liveness`, and `/readiness` beneath it.

Metrics contain source, window end, quality, coverage, request/failure counts,
P50/P95/P99, resource values and nullable container/pod health. Budgets contain
window bounds, observed requests, allowed/consumed/remaining failures, remaining
percentage, and burn multiplier. Quality can be `VALID`, `PARTIAL`, `NO_DATA` or
`STALE` as applicable. Unsupported measurements are null, not invented zeros.

The original planning document included additional optional endpoints such as
editing catalog records and rejecting proposals. The table above is the implemented
contract; unused proposed routes have not been exposed as fake successes.

## Workspace management additions

- `PUT /api/services/{id}` — ADMIN; updates `name`, `environment`, `description`,
  and `enabled`. The metric label and telemetry source remain immutable.
- `GET /api/users/{id}/assignments` — ADMIN; returns assigned service UUIDs.
- `DELETE /api/services/{id}/assignments/{userId}` — ADMIN; revokes a developer's
  service access immediately, including for an already-issued session token.

Assignments are serialized under a service-row lock. Paused collection retains
history and does not stop the monitored application.

## Role-specific sign-in

`POST /api/auth/login` accepts `email`, `password`, and optional `consoleRole`
(`ADMIN`, `SRE`, or `DEVELOPER`). The web consoles always send their selected role.
Valid credentials for a different role return HTTP 403 without an access token.
Wrong credentials return HTTP 401; an unsupported console role returns HTTP 400.
The field never changes the user's assigned role. Clients omitting it retain the
existing login behavior; all API authorization still uses the persisted account role.
Public registration continues to create Developer accounts only.
