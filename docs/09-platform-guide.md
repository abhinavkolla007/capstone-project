# Complete platform runbook

This supersedes the implementation status in the original Phase 1 guide.

## Modules: what, why, how and files

All Java paths start at `backend/reliability-platform/src/main/java/com/cloudreliability/platform`.

| Module | Purpose, mechanism and important methods | Files |
|---|---|---|
| Persistence | JPA field-mapped entities use UUIDs and optimistic versions. Flyway applies schema changes before Hibernate validates them. Repository methods perform bounded-by-time history queries. | `entity/*`, `repository/*`, `src/main/resources/db/migration/V1__platform.sql`, `V2__integrity.sql` |
| Authentication | `register` always creates DEVELOPER and hashes passwords; `login` verifies BCrypt and issues a one-hour JWT. `current`, `admin`, `operator`, and `service` recheck account role/assignments from the database. | `service/AuthService`, `security/SecurityConfiguration`, `security/AccessService`, `controller/AuthController` |
| Catalog and administration | Register logical services using validated metric labels; assign users and configure bounded SLO policy values. UUIDs do not grant access by themselves. | `controller/ReliabilityController`, `controller/OperationsController`, `service/PlatformQueryService` |
| Instrumentation | A servlet filter times only `/api/` traffic, classifies failures and records an OTel counter/histogram. Callback gauges read actual JVM/process/Linux data. | `services/common/.../RequestMetricsFilter`, `TelemetryConfiguration` |
| Demo behavior | `execute` applies bounded latency/CPU/allocation/error behavior. Faults expire after five minutes; the control route requires a token. Shared code is compiled into three independent service JARs. | `services/common/.../FaultService`, `DemoController`, three Maven modules |
| Collection | `collect` aligns to UTC minutes; `collectService` queries counts, buckets, percentiles and resources. `query` uses a configured Prometheus origin, bounded timeout and URL encoding. | `telemetry/TelemetryCollector`, `telemetry/PrometheusService` |
| SLI | `calculate` weights actual counts and returns null for no requests. `aggregate` merges cumulative histograms. `percentile` is the educational nearest-rank implementation. | `sli/SLIService`, `sli/LatencySLIService` |
| SLO | `generate` checks 7/15/30-day coverage and traffic, then subtracts a safety margin or selects a latency bucket with headroom. `approve` locks the service and retires its old target atomically. `generateFromReview` explicitly labels synthetic calibration. | `slo/SLOGenerationService` |
| Budget/burn | `calculate` computes allowed/consumed/remaining bad events; negative remaining values record overspend. Burn divides the recent bad fraction by its permitted fraction. Budget query returns per-objective coverage and source-window bounds. | `errorbudget/*`, `service/BudgetQueryService` |
| Evaluation | `ingest` locks a service, ignores duplicate source/window snapshots, persists and evaluates. Replaying a window cannot advance recovery. | `service/EvaluationService` |
| Anomalies | `detect` compares current P95 to preceding samples, using z-score, relative deviation and an absolute floor. The tested point is excluded from its baseline. | `anomaly/AnomalyDetectionService` |
| Incidents | `evaluate` opens or updates a condition, resets recovery streak on failure, and resolves after consecutive valid healthy windows. `resolveRecoveredIncidents` closes episodes only when related alerts recover. | `alert/AlertService` |
| Recommendations | `recommend` describes observed CPU/memory/database evidence, a possible cause, qualitative confidence and suggested investigation. It never changes infrastructure. | `recommendation/RecommendationService` |
| Review data | `seed` creates labeled fixtures and generated targets; `tick` advances synthetic measurements; `setFault` selects an expiring review scenario. | `service/DemoDataService`, `config/Bootstrap` |
| Retention | `clean` retains 35 days of detailed telemetry/evaluations; incident history remains. | `service/RetentionService` |
| AWS/Kubernetes | `cpu` reads EC2 CPU history using the SDK credential chain. `read` checks pods with an in-cluster token and CA verification. Neither adapter mutates infrastructure. | `cloud/CloudWatchService`, `cloud/KubernetesHealthService`, `controller/CloudController` |
| Frontend | Axios uses a session-stored JWT; polling refreshes fleet data. Service detail shows history, proposals and recommendations; operator actions use secured API routes. | `frontend/reliability-dashboard/src/main.jsx`, `style.css` |

## Dependency rationale

Spring Web supplies HTTP/JSON/Tomcat; Validation checks DTOs/configuration; Actuator
supplies health/probes. JPA supplies Hibernate and repositories. PostgreSQL JDBC
connects to the database. Flyway core plus its PostgreSQL module manage migrations.
Security and OAuth2 resource-server bring JWT validation/JOSE without hand-written
cryptography. The AWS CloudWatch SDK is optional at runtime. OTel autoconfigure and
OTLP exporter supply demo instrumentation. JUnit, AssertJ, Spring Test and Mockito
support tests; Testcontainers checks PostgreSQL behavior; H2 speeds up MVC tests.
The React build uses Vite, Axios, Recharts, Tailwind and Lucide icons. Exact npm
versions are pinned in the lockfile. Java dependencies are managed by the Boot
parent, with OTel and AWS versions pinned where needed.

## Local configuration

`node scripts/init-local.mjs` generates `.env` and `.local/access.txt` without
replacing them if they exist. Compose loads `.env`; raw Spring Boot does not.

| Variable | Use |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | At least 32 UTF-8 bytes for HMAC signing |
| `BOOTSTRAP_EMAIL`, `BOOTSTRAP_PASSWORD` | Creates the first administrator if that email does not exist |
| `DEMO_ENABLED`, `DEMO_TOKEN` | Enables labeled review history and restricted demo fault controls |
| `PROMETHEUS_URL`, `COLLECT_ENABLED`, `POLL_MS` | Collector address, enable flag and interval |
| `KUBERNETES_ENABLED` | Reads pod health inside Kubernetes only |
| `SERVER_PORT`, `SERVER_ADDRESS` | Listener configuration |
| `GRAFANA_PASSWORD` | Separate local Grafana administrator password |

Changing the bootstrap password after account creation does not reset the stored
password. The application deliberately does not overwrite existing user credentials.

For a host-based Java run with the Compose DB/monitoring services:

```bash
set -a
source .env
set +a
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
SERVER_PORT=8081 DEMO_ENABLED=true "$JAVA_HOME/bin/java" -jar backend/reliability-platform/target/reliability-platform-1.0.0-SNAPSHOT.jar
```

Do not run this while the Compose backend owns port 8081. Host-run fault forwarding
uses Compose service DNS and therefore belongs in Docker; use the synthetic review
controls or run the backend container for the live fault demonstration.

## Expected behavior and troubleshooting

| Symptom | Investigation / correction |
|---|---|
| JSON at port 8080 | That is the original status API. Open the completed UI on port 5173. |
| Cannot connect to Docker / paused containers | Resume Docker Desktop. `docker compose ps` should show running containers. |
| Login fails | Read the generated local access file; wait for bootstrap completion. Check `docker compose logs backend`; do not paste secrets into logs. |
| API 401 | JWT expired/missing or account disabled. Sign in again. |
| API 403 / service 404 | Check role and service assignments; developers cannot create services or view unassigned ones. |
| NO_DATA or PARTIAL | Start the bounded load generator, inspect Prometheus target health, and wait for a full minute. Missing/stale data is not success. |
| Cannot generate an SLO | A minimum covered history and request volume is required. Use the explicit review-baseline option only for demonstrations. |
| Alert remains after acknowledgment | Acknowledgment records human response. Recovery requires valid healthy evaluations. Rolling burn/budget history remains. |
| No pod metrics in Compose | Pod health is Kubernetes-only. CPU/memory/disk/network reflect the instrumented process/container context. |
| No network gauge on macOS host services | The demo network gauge reads Linux `/proc/net/dev`; run containerized services for it. |
| Unexpected backend 500 | Read server logs; client responses intentionally omit internal stack traces. |
| Flyway checksum error | Do not edit applied migrations. Add a new migration to evolve the schema. |
| Testcontainers connection failure | Check Docker is running and `DOCKER_HOST` points to the local socket. |

Database latency in the demo is a controlled timer, not a real database query.
CPU pressure performs bounded computation; memory pressure performs transient
allocations. Neither promises an exact utilization percentage. The review source
can demonstrate deterministic resource correlations without presenting them as live.

## Data semantics and limitations

Availability/current error rate refers to the latest completed interval. Burn
refers to the last five minutes. Error-budget history covers a rolling 30-day range;
`GET /api/error-budget/{id}` returns its actual observed coverage. The table's
remaining percentage is an observed-request budget, not proof of complete 30-day
coverage. Whole-window histogram counts, not averaged percentile samples, determine
latency objectives. Chart history is capped at about 1,000 points by sampling;
calculations always use unsampled stored data.

The SLO training algorithm uses a configurable safety margin. Its usefulness must
be evaluated on held-out periods; the current project does not claim a measured
ML accuracy score. Single-process scheduling and in-memory login throttling are
intentional student-scale choices. Run one backend replica.
