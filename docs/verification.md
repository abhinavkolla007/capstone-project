# Completed-platform verification

**Latest recheck: 29 September 2026.** See the September 29 section of the
[application audit](13-audit.md) for 53 passing automated tests, 52 isolated API
requests, successful builds/configuration validation, live fault/recovery checks,
browser coverage, the stale-metric display correction, and remaining limitations.
Earlier results below describe their original dated snapshots.

Verified locally on 25–26 September 2026, macOS arm64, Java 21.0.8,
Maven 3.9.11, Spring Boot 3.5.16 and Docker Desktop. This replaces the historical
Phase 1 report. The packaged backend is `reliability-platform-1.0.0-SNAPSHOT.jar`.

## Automated checks

| Check | Result | Evidence |
|---|---|---|
| Backend `mvn verify` | 26 tests passed; zero failures, errors or skips | `backend/reliability-platform/target/surefire-reports/`, `.local/backend-tests.log` |
| Real PostgreSQL integration | Flyway migrations, Hibernate schema validation, ingestion replay, alert deduplication and recommendation evidence passed | `PostgresIntegrationTest` using PostgreSQL 17 Testcontainers |
| Demo services `mvn verify` | Three service startup tests passed | `services/*/target/surefire-reports/`, `.local/services-tests.log` |
| React production build | Passed with Vite 8.3.1 | `.local/frontend-build.log` |
| Docker image builds | Backend, frontend and demo images built successfully | `.local/*build.log` |
| Terraform | Formatting and provider-backed validation passed; AWS provider locked at 5.100.0 | `terraform/.terraform.lock.hcl` |

Tests include weighted SLIs, zero traffic, request budgets and overspend, burn
rates, historical targets, latency histograms, anomaly baselines, API validation,
security and safe errors. These are focused correctness tests, not a claim of
exhaustive security or load-test coverage.

The final alert fix retains new recommendation evidence when a different alert
condition joins an existing incident. Repeated evaluations still deduplicate that
condition. Its PostgreSQL regression assertion verifies two conditions share one
incident and each records the database evidence.

## Docker end-to-end checks

The running stack includes PostgreSQL, backend, frontend, three instrumented Java
services, OpenTelemetry Collector, Prometheus and Grafana. Data persists across
container recreation. Local ports are bound to loopback.

`node scripts/smoke-test.mjs --assert-live` passed on 26 September after rebuilding
the backend: login, six-service catalog, approved review objectives, alerts and
all three live services with VALID telemetry and approximately 516 requests per
minute each. Request counts can be fractional because Prometheus extrapolates
counter increases over scrape intervals.

On 25 September, the live HTTP-failure scenario produced a critical burn alert at
approximately 60.29×. The fault was reset and the alert acknowledgment was verified
in the browser. Normal recent traffic does not erase the rolling budget already
consumed; Payment Service can remain CRITICAL with zero recent burn for this reason.

A repeatable database-delay timing check is available:

```bash
node scripts/measure-detection.mjs
```

It requires running traffic, valid telemetry and a recovered latency baseline,
introduces a bounded delay in the bundled user service (or the service selected
with `MEASUREMENT_SERVICE`), checks a newly created
latency alert and database recommendation, and restores normal operation in
`finally`. Results are written to [results/detection.json](results/detection.json).
The service also expires faults after five minutes if the client is interrupted.

The successful user-service run on 26 September measured P95 rising from 72.14 ms
to 975 ms, with the simulated database timer at 640 ms. The new latency alert was
created 101.461 seconds after fault initiation and observed by the polling client
after 105.953 seconds. The database recommendation was verified and the fault
reset. These times include scraping, collection scheduling and evaluation; they
are not isolated Java processing times. This service had no approved availability
SLO, so its burn rate was correctly null.

The first payment timing attempt correctly produced a burn alert but did not
produce a statistical latency alert within four minutes: traffic had only recently
resumed, leaving fewer than five preceding valid latency samples when the spike
began. The timing script now rejects an insufficient baseline before injecting
a fault. This limitation is separate from SLO burn detection.

## Local Kubernetes

Deployed successfully to the existing `docker-desktop` cluster in namespace
`reliability`. All nine long-running pods were Ready on 26 September, and the
backend rollout after the final fix completed successfully. The bounded load job
completed separately. PostgreSQL uses a persistent volume; Kubernetes monitoring
storage is intentionally ephemeral for this local demonstration.

The authenticated smoke test against the forwarded frontend on port 5174 passed
on 25 September with valid telemetry from all three services. Namespace-scoped
pod-read access is configured for the collector in the backend. No remote cluster
or AWS resource was created.

## Browser verification and screenshots

Verified desktop layout at 1440 pixels and mobile layout at 390 pixels (no page
overflow), login, populated review/live views, service detail charts and objective
explanations. Alert acknowledgment was exercised successfully. Screenshots show
actual browser output; review history is explicitly labeled synthetic.

- [Review overview](screenshots/review-overview.jpg)
- [Live payment details](screenshots/live-payment.jpg)

The dashboard is at **http://localhost:5173**. The original port 8080 status API
is not the React application. Generated credentials remain in the ignored,
owner-readable `.local/access.txt` file.

## Limits of verification

- AWS CloudWatch and Terraform configuration are implemented; no AWS plan/apply
  or authenticated CloudWatch call was executed.
- GitHub Actions workflows are supplied; remote CI, registry publication and
  protected deployment have not run without a configured repository and secrets.
- The Postman collection is supplied and JSON-validated. The recorded API checks
  used the Node smoke script, not a claimed Postman execution.
- Synthetic review history is not 30 days of real production traffic. Live demo
  targets calibrated from that history retain an explicit source warning.
- Detection timing is a single local functional sample. Isolated ingestion time,
  alert transaction time, comparative instrumentation overhead, held-out target
  attainment and false-positive rates require repeated controlled experiments.
  No unmeasured accuracy or overhead percentage is claimed.
- One backend replica is supported for scheduled collection and in-memory login
  throttling. Recommendations are advisory; no infrastructure is changed by them.

## Personal account pages — 26 September 2026

Added separate /signin and /signup pages with password confirmation, visibility
controls, browser autofill, validation and accessible success/error messages.
The targeted SecurityIntegrationTest suite passed all three tests, covering
personal credentials, duplicate registration, incorrect passwords, normalized
email login, authenticated identity and assigned-service access. The updated
frontend production build passed. These are additional targeted checks after
the full backend run above.
Browser checks confirmed direct /signup navigation, required email/password and
confirmation fields, navigation to /signin, successful credential-based sign-in,
and sign-out. The [sign-up screenshot](screenshots/signup.jpg) shows the deployed
page. Both Docker Compose and local Kubernetes frontend rollouts completed.

## Complete web workflows — 26–27 September 2026

- Full backend verification: **31 tests passed, zero failures/errors/skips**.
  Evidence: `.local/workspace-tests.log` and Surefire reports.
- Frontend workflow tests: **3 passed**, covering direct-link round trips,
  source/search/health filtering and paused/missing-data presentation.
- Production frontend build and Prettier format check passed.
- Backend and frontend images built; Docker Compose and local Kubernetes
  deployments updated successfully. The final frontend rollout completed on
  27 September.
- Browser checks: sign-in, service search without changing overview counts,
  keyboard service navigation, saved service URLs surviving reload, service
  save, invalid-policy rejection, valid-policy save, SLO proposal/approval,
  recommendation acceptance and Accepted filtering, alert acknowledgment,
  incident drill-down, guide links, and mobile layout at 390 pixels without
  horizontal page overflow.
- Duplicate service registration displayed its error and retained entered form
  values. Assignment listing and management controls loaded; assignment and
  revocation authorization were exercised by integration tests against isolated
  accounts rather than changing existing user permissions during browser QA.
- Export preview displayed the selected records and Copy JSON confirmed success.
  The download link is implemented, but the embedded browser did not report a
  completed file download. That specific browser capability remains unverified;
  copying the export or downloading in a standard browser is available.

[Current workspace screenshot](screenshots/completed-workspace.jpg).
See [the workflow guide](11-web-application.md) for pages, actions and permissions.
# Separate sign-in consoles — September 27, 2026

- Added `/signin` console selection and dedicated `/signin/admin`, `/signin/sre`,
  and `/signin/developer` pages. Signup remains Developer-only.
- Backend verification: 35 tests passed, zero failures/errors/skips. Includes
  successful logins for every role, all mismatched-role combinations denied
  without tokens, invalid console validation, and existing authorization tests.
  Evidence: `.local/console-backend-tests-host.log`.
- Frontend: 5 tests passed, formatting check and production build passed.
- Docker backend and frontend images rebuilt and deployed locally.
- Browser: Admin login reached the dashboard, sign-out returned to the selector,
  Admin credentials on the Developer console showed the server's role-mismatch
  error, and the SRE direct link survived a page reload.
- Screenshot: [Console selector](screenshots/signin-consoles.jpg).

## Final source and application audit — September 28, 2026

The [final audit report](13-audit.md) records repairs, 53 passing automated tests,
52 passing isolated HTTP workflow requests, browser checks, live fault detection,
configuration validation, cleanup, and verification limitations. It supersedes
earlier test counts above. The regular Docker application retains existing users
and data; the source ZIP intentionally contains neither credentials nor databases.

## Classic hero refresh — September 28, 2026

- Restored the SRE hero background to the original navy `#111e2e`.
- Replaced the layered illustration with a metallic silver cloud, polished ring,
  soft shadow, and embossed heartbeat. Animation starts automatically; no logo
  play/pause control is rendered. System reduced-motion preferences are respected.
- Frontend: all 6 existing tests and the production build passed. Docker frontend
  rebuilt and deployed. Browser verification confirmed the SRE form, navy color,
  new illustration, and absence of animation controls. The embedded browser uses
  reduced motion, so its preview shows the intentionally static accessible state.
- [Updated SRE sign-in screenshot](screenshots/sre-classic-cloud.jpg).

## Project-specific 3D automation illustration — September 28, 2026

- Replaced the silver cloud with actual CSS 3D service modules: User, Order,
  Payment, and a central SLO protection core. Moving telemetry paths, floating
  modules, a scanning outline, and an orbit illustrate Observe → Analyze → Protect.
- The illustration starts automatically without controls. At the user's request,
  the hero labels were removed and the logo keeps moving automatically, using
  slower cycles under reduced-motion preferences. Browser checks confirmed zero
  caption labels and a changing rotation matrix without interaction. It does not
  display live status.
- Six frontend tests, formatting, and production builds passed. The Docker
  frontend was updated and the final browser layout inspected.
- [Automation illustration](screenshots/reliability-automation.jpg).
