# Final system architecture

## Scope and deployment choice

Use one modular Java reliability backend, not a separate microservice for every
calculation. It is easier to run, test, and explain. Three small independently
deployed Spring Boot applications provide realistic monitoring targets. PostgreSQL
is the platform's durable store; Prometheus is the metrics time-series store.

```mermaid
flowchart TD
    Load[Controlled Java load generator] --> Demo[User / Order / Payment services]
    Demo -->|OpenTelemetry Java instrumentation: OTLP| Collector[OpenTelemetry Collector]
    Collector -->|Prometheus exporter: scrape| Prom[Prometheus]
    Infra[Host / container / Kubernetes exporters] --> Prom
    AWS[AWS CloudWatch: optional] --> Collect[Java telemetry collection]
    Prom -->|HTTP query API| Collect
    Collect --> Analyze[SLI calculations and historical analysis]
    Analyze --> Propose[SLO generation: statistical recommendations]
    Propose --> Approve[SRE approves immutable policy version]
    Approve --> Evaluate[Error budgets and burn rates]
    Analyze --> Evaluate
    Analyze --> Anomaly[Anomaly detection]
    Evaluate --> Incident[Alerts and incident lifecycle]
    Anomaly --> Incident
    Incident --> Recommend[Evidence correlation and recommendations]
    Collect --> DB[(PostgreSQL)]
    Propose --> DB
    Evaluate --> DB
    Incident --> DB
    Recommend --> DB
    DB --> API[Spring Boot REST API + JWT + RBAC]
    API --> UI[React reliability dashboard]
    Prom --> Grafana[Grafana infrastructure dashboard]
```

Arrows from PostgreSQL to the API represent reads through JPA repositories.
Controllers delegate to services, which use repositories. Scheduled ingestion
calls the same application services. The collector is a module of the platform.

## Telemetry contract

Start with a configurable 60-second collection interval and UTC, half-open
windows `[start, end)`. Store each service/window once. Use Prometheus `increase`
on request counters, summed across replicas, rather than subtracting raw counter
values manually. Counter resets and pod restarts must not produce negative traffic.
Prometheus extrapolates increases, so use decimal counts and avoid rounding before
ratios. Use `rate` for throughput. Exclude actuator and failure-control routes.

Classify HTTP 5xx as failures; document a policy choice that 4xx are successful
server handling for this demo. Thus `successful + failed = total`. A future
business-success SLI can use a separate explicit classifier. Do not change the
classifier silently for an existing SLO version.

Use latency histogram bucket increases across replicas. Derive P50/P95/P99 with
`histogram_quantile` in Prometheus and carry the result into Java. For a Java
educational unit test with raw samples, use sorted nearest-rank percentiles.
**Never average replica percentiles or per-minute percentiles** to obtain a true
whole-window percentile. Preserve bucket counts for longer-window calculations.
Seconds from instrumentation become milliseconds at the Java boundary.

A latency SLI needs `requests within threshold / total`, not just P95. Configure
explicit histogram boundaries covering candidate SLO thresholds. Only recommend
a threshold supported by the histogram. P95 is a useful chart, not a substitute
for the good-event count.

CPU and memory percentages must declare their denominator (process/container
limit/host total). Infrastructure exporters supply network bytes per second,
disk utilization, container restarts, and pod readiness; Java HTTP instrumentation
alone does not provide all of these. A demo database timer captures simulated
database delay with a clearly labeled synthetic source.

Missing scrapes, zero traffic, and stale windows produce `NO_DATA` or `INSUFFICIENT_DATA`,
not 100% availability. Do not reuse a last known healthy value as new telemetry.
Poll failures are collection failures; they are not automatically user failures.
Track coverage, last-observed time, source, sample count, and data quality.

## Calculation definitions

For a valid window with total requests `N > 0`, failed `F`, and successful `G`:

```text
availability = success rate = 100 × G / N
error rate = 100 × F / N
latency SLI = 100 × requests_at_or_below_threshold / N
allowed bad fraction = 1 - target_percent / 100
request budget = N × allowed bad fraction
consumed request budget = F
remaining request budget = request budget - F
remaining percentage = 100 × remaining / request budget
burn rate = (F / N) / allowed bad fraction
```

Use aggregated counts over the window, not an unweighted average of percentages.
Retain negative remaining budgets for honest overspend; the UI can clamp the
progress bar to zero while showing the deficit. Reject SLOs of exactly 100% for
this request-budget model because burn rate would divide by zero. With `N = 0`,
return a missing value with a reason instead of division or invented success.

For 99.9% and 100,000 requests: 100 bad requests are allowed. With 220 failures,
availability is 99.78%, error rate is 0.22%, and burn is 2.2×. The request's final
illustration mixed incompatible figures (99.78%, 2.8%, and 7.2×); actual outputs
will always use the formulas consistently.

For an optional **time-based** objective, 30 days × 24 × 60 × 0.001 = 43.2
minutes allowed downtime. Consumed downtime must come from independent timed
probe failures. A request failure fraction is not measured downtime. Show 43.2
minutes only as a theoretical equivalent until time-based probe data exists.

## Historical recommendations

1. Select a configurable 7-, 15-, or 30-day training window with sufficient
   covered intervals and request volume; reject incomplete history.
2. Aggregate weighted availability and daily variability, traffic, latency
   histograms, errors, and resource trends.
3. Propose an availability target using weighted historical availability minus
   configurable safety margin and variability allowance. Round **down** to the
   chosen precision and bound it to a configured admissible interval below 100%.
4. Propose a latency threshold by taking the whole-window P95, adding headroom,
   and rounding **up** to an available histogram boundary. Require a target
   fraction (initially 95%) and store the boundary with the objective.
5. Explain the inputs, history range, margin, data quality, and algorithm version.
   Review on held-out data rather than claiming ML prediction accuracy.
6. Store as `PROPOSED`. An SRE/ADMIN approves it; the old active target is retired
   atomically. Do not lower an active target automatically during an incident.

The initial intelligence is transparent statistical automation in Java. It is
not a trained machine-learning model. Success rate duplicates availability for
the initial classifier; error-rate targets can be derived from it rather than
treated as contradictory independent objectives.

## Budgets, alerting, and recovery

Budgets use the active SLO's rolling window (initially 30 days). Burn also has a
short evaluation window, initially 5 minutes, always returned with the result.
Future paired windows can require both short and long burn to exceed thresholds.
Thresholds, minimum traffic, and consecutive failing evaluations are configurable.
Do not mix a five-minute burn ratio with a 30-day observed availability in one
unlabeled example.

Evaluate persisted snapshots transactionally. Deduplicate active alerts by
service + SLO + condition. Alert states are `OPEN → ACKNOWLEDGED → RESOLVED`;
acknowledgment records a human response, not recovery. Recovery requires a
configurable healthy streak. One incident groups related alerts; recommendations
have their own review status. Missing data raises a separate telemetry alert.

Anomalies compare current windows to a preceding baseline, excluding the point
being tested. Use a minimum sample count, a variance floor, absolute thresholds,
and z-score/deviation rules. Constant baselines must not divide by zero.

Root-cause output says **possible cause**, lists timestamps and supporting CPU,
memory, and database evidence, and suggests investigation. A qualitative
confidence label reflects evidence strength, not a calibrated probability.
Where enough aligned samples exist, expose Pearson correlation with sample count;
correlation is not proof of causation. No automatic infrastructure mutations.

## Security and operations

Phase 3: BCrypt passwords, short-lived signed JWTs, issuer/audience/expiry checks,
and server-side role and assignment checks. Registration always creates a
DEVELOPER; the request cannot select ADMIN. Bootstrap an admin using an explicit
operator-only mechanism with an external secret. Never log tokens or passwords.
Use TLS when deployed, explicit CORS origins, request bounds, and login throttling.

Restrict collection destinations to an operator-controlled allowlist; ordinary
users must not register arbitrary fetch URLs (SSRF). Apply collection timeouts,
bounded retries, and query windows. A single scheduler is adequate initially;
multiple backend replicas require a database lease before scheduling work.

Local final deployment uses Compose. Kubernetes uses config maps, generated
secrets, probes, resource requests/limits, ClusterIP services, and one ingress.
Optional AWS begins with a small EC2 host/ECR and CloudWatch reads via an IAM
role; RDS/EKS are optional additions, not prerequisites. Restrict security groups
and add budget controls. Do not provision paid resources during local development.

## Source references

- [Spring Boot Actuator endpoints](https://docs.spring.io/spring-boot/3.5/reference/actuator/endpoints.html)
- [Prometheus query functions](https://prometheus.io/docs/prometheus/latest/querying/functions/)
- [OpenTelemetry Java instrumentation](https://opentelemetry.io/docs/zero-code/java/agent/)
- [Google SRE: alerting on SLOs](https://sre.google/workbook/alerting-on-slos/)
