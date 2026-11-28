# AI-Driven Cloud Reliability & SLO Automation Platform

**Stratum** is a working Java/Spring Boot reliability platform with a React dashboard,
PostgreSQL persistence, JWT authentication, OpenTelemetry instrumentation,
Prometheus collection, statistical SLO recommendations, budgets, burn-rate alerts,
and evidence-based investigation suggestions.

The intelligence is explainable Java statistics and rules. It is not an AI chatbot
or a trained machine-learning model. Infrastructure recommendations are advisory.

## Run the complete local project

Requirements: Docker Desktop running, Docker Compose, and Node.js for generating
local secrets. Java and Maven are needed only when building/testing outside Docker.

```bash
cd cloudproject # or open a terminal inside your extracted project folder
./scripts/start-local.sh
```

Open **[http://localhost:5173](http://localhost:5173)**. Your generated administrator
email and password are in [.local/access.txt](.local/access.txt). That file and
`.env` are ignored by Git and created with owner-only permissions. The initializer
preserves existing credentials. Do not publish either file.

### Personal accounts

Choose your console at [Sign in](http://localhost:5173/signin):
[Admin](http://localhost:5173/signin/admin),
[SRE](http://localhost:5173/signin/sre), or
[Developer](http://localhost:5173/signin/developer).
Each console checks your account's assigned role before signing you in. Use the
generated administrator credentials in the Admin console. Existing accounts and
passwords continue to work in their matching console.

Open [Sign up](http://localhost:5173/signup) to create your own account using an
email address and a password of at least 12 characters. Confirm the password,
then use [Developer sign in](http://localhost:5173/signin/developer) with those same credentials.
Passwords are hashed with BCrypt and accounts persist in PostgreSQL.

New accounts have developer access. An administrator assigns services through
**Settings → People & permissions → Assign a service**. Registration never grants
administrator access. The generated setup account remains available for initial
workspace administration.

The old Phase 1 URL on port 8080 is a status API. The completed **dashboard is on
port 5173**, and the new backend is on port 8081 so it can coexist with the original
terminal process. You may stop that old process with Ctrl+C.

| Local address | Purpose |
|---|---|
| [localhost:5173](http://localhost:5173) | React dashboard, login, services, objectives, incidents and administration |
| [localhost:8081/actuator/health](http://localhost:8081/actuator/health) | Backend health |
| [localhost:9090](http://localhost:9090) | Prometheus query explorer |
| [localhost:3001](http://localhost:3001) | Grafana infrastructure dashboard; separate generated credentials |
| `localhost:5433` | PostgreSQL, database/user `reliability`; generated password in `.env` |

`docker compose stop` stops the platform while preserving its data. Use
`docker compose --profile load up -d` to resume. The traffic generator runs for one
hour at four workers; restart it to repeat a demonstration. `docker compose down`
removes containers but preserves named volumes. Adding `-v` would delete the data.

## What is implemented

For a smaller working folder or a portable source ZIP, see
[Cleanup and packaging](docs/12-maintenance.md). Cleanup preserves local credentials
and Docker database volumes. Rebuilding host dependencies needs network access.

- Java 21, Spring Boot 3.5.16, Maven, Spring Data JPA/Hibernate, PostgreSQL and Flyway.
- Registration/login, BCrypt, one-hour signed JWTs, ADMIN/SRE/DEVELOPER permissions,
  service assignments, account-level login throttling and generic error responses.
- Three independently packaged Spring Boot demo services and bounded Java traffic.
- OpenTelemetry Java SDK counters, histograms and resource gauges → OTLP Collector
  → Prometheus → scheduled Java collection, including freshness and coverage.
- Availability/error/success SLIs and histogram latency percentiles; historical
  availability and latency SLO proposals with explicit operator approval.
- Request-based budgets, overspend, five-minute burn rates, data-quality signals,
  latency anomaly detection, deduplicated alerts, acknowledgment and recovery.
- Incident grouping, possible-cause evidence, qualitative confidence and suggestions.
- React/JavaScript, Axios, Tailwind CSS, Recharts, responsive fleet and service views.
- Docker Compose, Grafana provisioning, local Kubernetes resources and deployment
  script, GitHub Actions build/test/image workflows, optional reviewed deployment.
- Optional AWS EC2 CloudWatch read adapter and small validated Terraform configuration.

## Demonstrate reliability degradation

The dashboard has two explicitly separate sources:

**Review data** contains generated historical fixtures and synthetic resource
signals for an immediate project review. It is always labeled; it is not live
production history. Three review services are initialized when `DEMO_ENABLED=true`.

**Live telemetry** is collected from actual requests to the three demo containers.
Allow at least two scrapes and a complete minute before evaluating it. A restart
or scrape gap may initially show `PARTIAL` or `NO_DATA`.

1. Sign in and explore the review services. Open Payment Service to inspect budgets,
   recommendations, latency, CPU and memory.
2. Switch to Live telemetry and open Payment Service.
3. Generate an availability SLO from real history, or explicitly select **Use
   synthetic review history for this live demonstration**. The latter is labeled
   in the proposal; it is not suitable as a production-calibrated target.
4. Read the explanation and approve the proposal. A latency objective can be
   generated separately, using merged histogram counts and measured boundaries.
5. Select **HTTP failures** or **Database delay** from the controlled scenario menu.
   Wait for the next collection window. Inspect availability, P95 and burn rate.
6. Open Incidents and acknowledge the alert. Restore normal operation, then wait
   for the recent burn window and recovery streak. The rolling budget stays spent.

Faults expire after five minutes. Fault controls only address the bundled services,
require an operator role and demo token, and can be disabled with `DEMO_ENABLED`.
The database delay is simulated; there is no real payment transaction.

## Reliability definitions

For a valid window, availability = successful requests / total requests × 100.
HTTP 5xx are failures; HTTP 4xx count as handled requests in this educational policy.
At 99.9%, the permitted bad fraction is 0.001. 100,000 requests allow 100 failures.
220 failures mean 99.78% availability, −120 requests remaining, and 2.2× burn.

No traffic is **NO_DATA**, not 100% availability. Latency percentiles come from
histograms, not averaged percentiles. The budgets API reports coverage: a budget
computed from incomplete history describes only observed requests. Request failure
counts are never presented as measured downtime. The familiar 43.2 minutes at
99.9% over 30 days is only a theoretical time-based equivalent.

## Architecture

```mermaid
flowchart LR
  Traffic[Java load generator] --> Services[User / Order / Payment]
  Services -->|OpenTelemetry SDK / OTLP| Collector[Collector]
  Collector -->|scrape| Prometheus
  Prometheus --> Java[Java telemetry and SLI engine]
  Java --> SLO[Historical SLO proposals + approval]
  Java --> Budget[Budgets / burn / anomalies]
  SLO --> Budget
  Budget --> Alerts[Incidents + recommendations]
  Java --> DB[(PostgreSQL)]
  Alerts --> DB
  DB --> API[JWT-protected Spring REST APIs]
  API --> React[React dashboard]
  Prometheus --> Grafana
  AWS[Optional CloudWatch] --> API
```

One modular backend owns the reliability logic. Separate demo processes supply
real measurable failures. PostgreSQL keeps durable evaluations; Prometheus retains
metrics for 35 days. Kubernetes pod health uses namespace-scoped read-only access.

## Tests and verification

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
mvn -f backend/reliability-platform/pom.xml verify
mvn -f services/pom.xml verify
cd frontend/reliability-dashboard
npm ci
npm test
npm run build
```

PostgreSQL integration tests require Docker and Testcontainers; no H2 substitution
is used for migration validation. H2 is used for fast MVC/security tests only.
On this Mac, if Docker discovery needs help, export
`DOCKER_HOST=unix://$HOME/.docker/run/docker.sock` before Maven.

From the project root, after the stack starts:

```bash
node scripts/smoke-test.mjs --assert-live
node scripts/smoke-test.mjs --exercise
# After complete collection windows:
node scripts/smoke-test.mjs --assert-live --assert-fault
node scripts/smoke-test.mjs --recover
```

`--exercise` explicitly approves review-derived demo targets on the live payment
service and enables a temporary HTTP failure scenario. The script reads local
credentials without printing passwords or JWTs. See [verification](docs/verification.md)
for the actual checks completed and the limits of those checks.

## Documentation

- [Architecture and calculation semantics](docs/01-architecture.md)
- [Repository structure](docs/02-folder-structure.md)
- [Database and migrations](docs/03-database.md)
- [Module/class guide](docs/04-modules.md)
- [Implemented API list](docs/05-api.md)
- [Development phases and evaluation plan](docs/06-development-phases.md)
- [Installations](docs/07-installation.md)
- [Original Phase 1 guide](docs/08-phase-1.md)
- [Complete platform runbook](docs/09-platform-guide.md)
- [Kubernetes, CI/CD and AWS](docs/10-deployment.md)
- [Web application workflows](docs/11-web-application.md)
- [Cleanup and packaging](docs/12-maintenance.md)
- [Final audit and verification boundaries](docs/13-audit.md)
- [Postman collection](docs/postman/platform.postman_collection.json)

## Dashboard screenshots

![Review overview — synthetic history is labeled](docs/screenshots/review-overview.jpg)

[Live payment service details](docs/screenshots/live-payment.jpg) · [Measured detection result](docs/results/detection.json)

## Scope and future enhancements

This is a production-inspired student system, not a production SRE control plane.
Use one backend replica for its scheduler and login rate limiter. Next enhancements
include distributed scheduling, time-based probes, paired-window burn alerts,
calibrated correlation/ML models, tracing storage, and external notifications.
AWS provisioning and remote CI publication require your own account/repository;
no AWS resource is provisioned simply by running the local project.
