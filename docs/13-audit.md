# Application audit

## GitHub preparation — October 23, 2026

- Fixed three high-severity npm dependency findings by updating Vite from 8.3.1
  to 8.3.5 and refreshing compatible transitive packages, including
  follow-redirects 1.16.1 and source-map-js 1.2.2. The follow-up npm audit reported
  zero known vulnerabilities. The frontend's six tests, formatting check and
  production build passed after the updates.
- The complete backend build passed with 39 tests, zero failures/errors/skips,
  including PostgreSQL/Testcontainers. Three demo-service tests, two initializer
  tests and three packaging tests passed: 53 automated tests in total.
  An initial PostgreSQL test attempt failed while Docker was stopped; rerunning
  after Docker startup passed without changing application logic.
- Backend, frontend and demo Docker images built from the checked source.
- The isolated application audit passed 52 HTTP requests, covering authentication,
  all roles, catalog edits, assignment revocation, policies, objective approval,
  budgets, incidents and recommendation review.
- CI now runs the frontend formatting check and rejects high-severity npm audit
  findings in addition to its existing tests and builds.
- Git was initialized inside the project, independently of the unrelated parent
  directory's repository. Local AWS/Kubernetes credentials and tool metadata are
  explicitly ignored. Candidate source files were scanned for matching local
  secret values and private-key markers without printing credentials.
- Added Git attributes enforcing LF line endings for text and preserving binary
  screenshots, so global CRLF checkout settings cannot break shell scripts.
  The portable source archive includes these attributes.
- Removed an unused empty root package-lock.json; the actual frontend lockfile
  remains versioned with the patched dependencies.

Advisory references:
[follow-redirects](https://github.com/advisories/GHSA-q3jh-wrc6-jgq8),
[source-map-js](https://github.com/advisories/GHSA-68fv-2mgg-jv7q), and
[Vite/launch-editor](https://github.com/advisories/GHSA-587h-7wmj-h5pm).

## Final recheck — September 29, 2026

Final source packaging was completed on **October 4, 2026** after an interrupted
session. Source comparison confirmed that the pending changes were limited to
the documented stale-metric display correction and verification documentation.
The separate guides were updated outside the project. The test and runtime
results below retain their actual September 29 date; they are not new October 4
runtime results.

## September 29 final recheck

The current source was rechecked and packaged after these results:

- **53 automated tests passed:** 39 backend (including actual PostgreSQL through
  Testcontainers), three demo-service startup tests, six frontend tests, two
  credential-initializer tests and three cleanup/archive tests. No backend tests
  were skipped. Java packaging, frontend formatting and production builds passed.
- Backend, frontend and demo Docker images built successfully. Initial offline
  Maven packaging lacked cached plugin dependencies; downloading those dependencies
  resolved the build issue without changing application dependencies.
- The isolated API audit passed **52 requests**, covering registration, all roles,
  authorization, service edits, assignments/revocation, policies, SLO approval,
  budgets, incidents and recommendation review.
- The locked npm dependencies reported **zero known vulnerabilities** at check time.
  Terraform initialization/validation passed without an AWS deployment. All local
  Kubernetes manifests passed a server-side dry run against docker-desktop.
- All three live demo services produced valid, nonzero request windows through
  OpenTelemetry, Prometheus and the Java collector. A temporary HTTP-failure
  scenario produced an active payment burn alert at approximately **44.14x**.
  Normal operation was restored. Following an interruption and Docker restart,
  the recovery check passed with zero recent payment failures, **0x burn** and
  resolved burn alerts. Historical budget consumption remained recorded.
- Browser checks covered Developer/SRE/Admin login, Developer visibility and
  restricted controls, all workspace pages, service search/clear, keyboard
  navigation, direct service-page reload, SRE 15-day proposal generation/approval,
  Admin service registration/pausing and policy saving, export preview/copy,
  sign-out, and 390-pixel layouts without horizontal page overflow.
- The SRE hero retained navy `#111e2e`. The protection ring's computed transform
  changed without interaction; the removed caption labels remained absent.

One display issue was corrected: service-detail P95 latency and recent burn now
show an unavailable value when the service telemetry is stale, consistent with
the service list. The frontend tests, format check and production build passed
again after this change. The rebuilt page displayed unavailable values for a
new service with no telemetry. The separate workflow/function guides were updated
outside the project and remain excluded from the source ZIP.

The embedded browser again did not report completion of a JSON download; preview
and Copy JSON passed. AWS calls/provisioning and remote GitHub CI/deployment remain
unverified. Mouse automation was unreliable in this browser session, so successful
interactive workflow checks used keyboard activation; this is not a claim that
every possible UI action or external integration was exhaustively exercised.

The application source and private runtime state are separated during packaging.
The final ZIP is checked for integrity, manifest hashes and private/generated-file
exclusions. The earlier audit below is retained as historical evidence.

## September 28 audit

This audit combines source review, a per-file integrity inventory, automated tests,
configuration validation, and runtime checks. A passing inventory does not mean
that every possible code path or external deployment has been exercised.

## Repairs made

- Validate omitted/invalid roles, recommendation decisions, and fault modes as
  HTTP 400 responses instead of unexpected server failures.
- Reject overlong UTF-8 login passwords without triggering a BCrypt error.
- Sort incident results across all services before limiting the result set.
- Preserve Kubernetes container readiness instead of replacing it with exporter counts.
- Exclude partial/missing request counts from frontend availability calculations.
- Join fresh review-data history continuously so 7-, 15-, and 30-day SLO training
  has sufficient coverage on a new installation. Existing user history is preserved.
- Restore a missing local credentials note from valid existing configuration;
  reject incomplete configuration without replacing existing passwords.
- Correct screenshot filename extensions, refresh installation instructions,
  and wait for demo-service rollouts in the optional deployment workflow.

## Repeatable verification

### Completed results

| Check | Result |
|---|---|
| Backend Java tests, including PostgreSQL/Testcontainers | 39 passed; no failures, errors, or skips |
| Three Spring Boot demo-service tests | 3 passed |
| Frontend workflow/routing tests | 6 passed |
| Local credential initialization tests | 2 passed |
| Cleanup and archive tests | 3 passed |
| Frontend production build and formatting | Passed |
| npm dependency audit | 0 reported vulnerabilities at audit time |
| Isolated API workflow audit | 52 requests passed |
| Docker images and fresh-database startup | Passed |
| Terraform validation | Passed; no AWS deployment performed |
| Kubernetes manifests | Server-side dry run passed on docker-desktop |

The 53 automated tests are separate from the 52 HTTP integration requests.
Local evidence is retained in ignored `.local/audit-*.log` files; logs and
credentials are intentionally not distributed.

Browser checks covered all three sign-in consoles, logout, Developer assignment
visibility and restricted controls, every navigation page, search empty states,
detail history ranges, direct-page reloads, SRE generation/approval of a 15-day
objective, and Admin service registration, pausing, and policy saving. Signup
rejects mismatched passwords. Export preview and Copy JSON worked. No browser
errors/warnings were recorded in the tested audit session.

The embedded browser did not report completion of a JSON file download, and a
Chrome automation session was unavailable. The download link's implementation
was reviewed, but saving that file is **not claimed as end-to-end verified**.
The export preview and Copy JSON provide a verified alternative.

Live requests passed through the demo services, OpenTelemetry, Prometheus, and
the Java collector. All three services produced valid nonzero request windows.
An isolated HTTP failure scenario produced approximately **56.04× payment burn**
and an active burn alert. Normal operation was restored after the test.
The final recovery check passed: payment requests had zero failures, recent burn
returned to **0×**, and burn alerts resolved. Overall health can remain critical
when the historical rolling error budget is spent; restoring traffic does not
erase failures from that budget.

The regular Compose application was updated with the tested images while keeping
existing accounts and database volumes. Backend, Prometheus, and Grafana health
checks passed, and Grafana's provisioned infrastructure dashboard was present.
See the [final sign-in screenshot](screenshots/final-signin.jpg).

Cleanup removed **275.3 MiB** of regenerated host dependencies and build output:
frontend `node_modules`/`dist`, the backend `target`, and the three demo-service
`target` directories. Source, lockfiles, local credentials, and database volumes
were preserved. Local editor upgrade logs are excluded from the source ZIP.

The backend suite includes formula, authorization, PostgreSQL migration,
assignment, incident, validation, telemetry, and history-coverage regression tests.
Frontend tests cover routing, source/search filters, data quality, and console roles.
Setup/packaging tests check credential preservation, dry runs, symlink boundaries,
and archive exclusions.

An isolated Compose project is provided for mutating integration checks. It uses
separate volumes and ports and does not change the regular workspace's users.
The override file uses `!override` tags and was verified with Docker Compose
2.39.1 (Docker Desktop).

```bash
node scripts/init-local.mjs
docker compose build backend frontend user-service
docker compose -p cloud-reliability-audit -f docker-compose.yml -f docker-compose.audit.yml --profile load up -d
# Wait for backend readiness at http://localhost:18081/actuator/health.
# Run soon after a fresh initialization while the seeded review incident is active.
node scripts/audit-api.mjs
# After at least two complete collection windows:
PLATFORM_URL=http://127.0.0.1:15173 node scripts/smoke-test.mjs --assert-live
# Optional controlled fault demonstration, only in this disposable environment:
PLATFORM_URL=http://127.0.0.1:15173 node scripts/smoke-test.mjs --exercise
# After complete collection windows:
PLATFORM_URL=http://127.0.0.1:15173 node scripts/smoke-test.mjs --assert-fault
PLATFORM_URL=http://127.0.0.1:15173 node scripts/smoke-test.mjs --recover
# Allow the five-minute burn window and healthy recovery streak to elapse:
PLATFORM_URL=http://127.0.0.1:15173 node scripts/smoke-test.mjs --assert-recovered
```

The API audit creates disposable Developer/SRE accounts, verifies permissions,
registers and edits a service, assigns and revokes access, saves policies,
approves availability and latency objectives, and reviews alerts/recommendations.
It is designed for a fresh audit database. Its temporary browser-test credentials
are kept only in ignored `.local/audit-accounts.json`.

To remove only this disposable environment after testing:

```bash
docker compose -p cloud-reliability-audit -f docker-compose.yml -f docker-compose.audit.yml --profile load down -v
```

Never substitute the normal project name in that cleanup command.

## File inventory and packaging

```bash
python3 -B scripts/check_source.py
python3 -B scripts/project_tools.py package
```

[The inventory](results/source-inventory.json) records each distributed file's
size, SHA-256, and applicable syntax/integrity checks. Java/JSX runtime semantics
are covered separately by builds, tests, and workflow verification. YAML configs
are also validated through their consuming tools. Local editor upgrade logs,
credentials, caches, binaries, Terraform state, and database files are excluded.
The release archive was extracted into a temporary folder and verified against
every inventory hash. ZIP integrity, executable startup-script permissions,
fresh credential initialization, and extracted-source checks passed. That audit snapshot contained 162 files (including the inventory). Later UI
updates and screenshots are described in [verification](verification.md); the
current archive inventory records the distributed files.

## Boundaries

AWS infrastructure is validated configuration, not an AWS deployment. Live
CloudWatch calls require an AWS account and IAM permissions and are not claimed
as tested. GitHub workflows are supplied and reviewed locally; they have not been
run against a remote repository in this audit. This is a single-backend educational
platform: recommendations are advisory and do not automatically change infrastructure.
