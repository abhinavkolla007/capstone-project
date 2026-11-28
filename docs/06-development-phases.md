# Incremental development and evaluation

The original phase plan below is retained for the project report. The modules have now been implemented; see verification.md for executed checks and 10-deployment.md for optional remote deployment. Before each future phase, explain
the module's purpose, architecture position, exact files, and data flow; after
implementation, update run steps, expected output, tests, and troubleshooting.
Do not treat design documents as evidence of deployed functionality.

| Phase | Deliverable | Completion check |
|---|---|---|
| 1 — Backend foundation | Java 21/Spring Boot, Maven, configuration, status API, errors, health | Maven verify passes; executable JAR serves status/health; bad routes/methods retain 404/405 |
| 2 — PostgreSQL | Local DB configuration, Flyway, initial entities/repositories, service catalog | Fresh migration, restart persistence, uniqueness/FK integration tests on PostgreSQL |
| 3 — Authentication | Register/login, BCrypt, JWT, ADMIN/SRE/DEVELOPER, assignments | Invalid/expired JWT, self-escalation, unauthorized object access and password leakage tests |
| 4 — Demo services | User/order/payment APIs, timed fault controls, Java load generator | Normal load, 500s, latency, dependency delay and reset verified; fault controls absent outside demo |
| 5 — OpenTelemetry | Java instrumentation, Collector OTLP receiver/exporter, histogram boundaries | A real request increments one metric stream; service/environment labels and units validated |
| 6 — Prometheus | Scraping, Grafana data source, Java collection with timeouts/idempotency | Queries match generated traffic; missing scrape and counter restart handled without false success |
| 7 — SLI engine | Counts, availability/error/success and latency histograms | Exact fixtures, zero traffic, partial windows, replica aggregation and histogram tests |
| 8 — SLO generation | Weighted history, margins, explanations, proposals/approval/versioning | Deterministic targets for 7/15/30 days; sparse history rejected; active SLO unchanged during faults |
| 9 — Error budgets | Request-based allowance, consumption and overspend | 99.9%/100,000 → 100 allowed failures; negative remainder retained; time-based equivalent labeled |
| 10 — Burn monitoring | Recent-window ratio, configurable thresholds and minimum traffic | 0.22% errors / 0.1% allowed → 2.2×; invalid 100% target and empty window guarded |
| 11 — Alerts | Severity, deduplication, acknowledgment, incident/recovery lifecycle | Repeated evaluations do not duplicate; acknowledgment is not resolution; recovery streak tested |
| 12 — Anomalies | Moving baseline, z-score, deviation rules, variance floor | Spike detection, constant series, sparse data and baseline exclusion tests |
| 13 — Recommendations | Evidence-based possible causes and corrective suggestions | High CPU/database delay fixtures produce traceable advisory recommendations, no mutation |
| 14 — React | Login, fleet overview, service detail, graphs, SLO review, alerts | Works against real secured API; empty/error/loading/NO_DATA states, role visibility, real screenshots |
| 15 — Docker | Multi-stage images, Compose stack, persistent volumes, readiness checks | Fresh local stack starts with documented environment; end-to-end demo survives restart |
| 16 — Local Kubernetes | Deployments, services, config maps, generated secrets, ingress | kind/Minikube deployment, probes, limits, pod termination and recovery tested |
| 17 — CI/CD | GitHub Actions builds/tests, images, optional deployment job | Pull requests verify; trusted branch publishes; deployment uses environment approval/secrets |
| 18 — Optional AWS | Minimal Terraform, ECR/EC2, CloudWatch adapter, role-based IAM | Local mode still works; limited IAM reads; cost review and teardown documented |

## Controlled demonstration runbook (after Phase 13)

1. Run baseline traffic for all three services. Prepare sufficient historical
   data for SLO generation. If accelerated synthetic history is used for a review,
   label it `DEMO` with its generation parameters; never call it 30 days of live data.
2. Generate a payment SLO and show training range, coverage, target, safety margin,
   and explanation. Approve it. Capture the policy version.
3. Record current request counts, availability, P95, and error budget.
4. Enable a time-limited payment fault with elevated database delay and HTTP 500s.
   Collect actual requests; do not inject fake dashboard outputs.
5. Wait for the configured scrape/collection/evaluation windows. Show degraded
   indicators, budget consumption, burn, and a deduplicated incident.
6. Show the supporting database/CPU evidence and its limitations. A database delay
   alone need not cause a high CPU reading; only present observed signals.
7. Acknowledge the alert, then reset/expire the fault. Show the recovery streak
   and resolution while explaining why the rolling budget remains spent.
8. Independently test high traffic, temporary container termination, and latency.
   A dead container with no completed HTTP requests may create a telemetry/probe
   failure rather than a request-based availability violation; explain that distinction.

## Evaluation protocol

| Question | Measurement |
|---|---|
| Are calculations correct? | Compare Java outputs to hand-calculated fixtures; record tolerances |
| Are recommendations useful? | Train on earlier intervals, evaluate attainment on later held-out intervals; compare a manually selected fixed SLO on the same data |
| How fast is detection? | `first detected evaluation time - fault start time`, with scrape/poll/window settings |
| How fast are alerts persisted? | `alert commit time - violation evaluation time` |
| How fast is processing? | Ingestion/evaluation duration distributions and per-window sample volume |
| What overhead is added? | Same workload with/without instrumentation; compare throughput, P95, CPU and memory |
| How noisy is detection? | False positives during healthy baseline and missed injected anomalies |

Report at least three repeated runs with hardware, concurrency, traffic rate,
versions, timestamps, and sample sizes. Do not claim an SLO-generation “accuracy”
percentage without defining the metric. Compare target strictness as well as
attainment: an excessively loose SLO can appear successful but be unhelpful.

JUnit 5 covers pure formulas. Mockito isolates repository/adapter interactions.
PostgreSQL integration tests cover persistence and transactional alert deduplication.
Postman collections grow with each API module. CI does not provision AWS for pull
requests. Deployment is a later explicit operator-controlled action.
