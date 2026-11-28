# PostgreSQL persistence

The running schema is defined by Flyway migrations in
`backend/reliability-platform/src/main/resources/db/migration/`. Hibernate uses
`ddl-auto=validate`; it does not silently update the database. PostgreSQL-specific
migration and alert-idempotency tests run with Testcontainers.

| Table | Durable data |
|---|---|
| `users` | Normalized email, BCrypt hash, role and enabled state |
| `cloud_services` | Logical name, metric label, environment, source, enabled state |
| `service_assignments` | User/service access join table |
| `telemetry_metrics` | Unique service/source/window snapshots, count/latency/resource/quality fields |
| `slos` | Objective kind, target, optional latency threshold, training provenance, approval |
| `slo_policies` | Training period, margins, data minima, burn thresholds, recovery count |
| `reliability_evaluations` | Persisted SLIs, availability budget, burn, objective ID and health |
| `alerts` | Deduplicated conditions, severity, evidence, acknowledgment and recovery |
| `incidents` | Grouped degradation episodes |
| `recommendations` | Possible cause, evidence, qualitative confidence, action and review |
| `cloud_resources` | Optional service-to-EC2 mappings, without credentials |

SLI and availability-budget fields share an evaluation row so the student project
can explain one atomic evaluation. The API also calculates per-objective budgets,
including latency budgets, from stored immutable-target history. It does not need
separate tables for every formula result.

UUIDs are generated in Java. Timestamps use PostgreSQL `timestamptz`. Prometheus
counts use double precision to preserve extrapolated fractional values; formula
tests assert numeric tolerances. Historical histogram buckets are serialized JSON
in a text column, parsed inside the Java analysis layer. JPA entities use field
access; API projection records deliberately expose only intended fields.

Unique indexes prevent duplicate email/metric labels and telemetry source/windows.
Partial unique indexes allow only one active SLO per service/kind and one active
alert per service/condition. Foreign keys link durable records. Transactions lock
the logical service during ingestion and objective approval. Existing objective
values are immutable through the API; approval retires a predecessor.

The hourly retention job removes detailed metrics/evaluations older than 35 days.
It keeps objectives, alerts, incidents and recommendation audit history. Production
scale would need pagination and retention policies for those longer-lived records.

`docs/schema.sql` is a readable copy of the initial schema plus constraints. Apply
migrations through Flyway, not by running both copies. `.env` supplies credentials;
PostgreSQL's named volume survives container recreation.
