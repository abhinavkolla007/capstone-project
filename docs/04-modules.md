# Implemented module guide

The complete module-by-module explanation is in [the platform guide](09-platform-guide.md).
It covers each module's purpose, data flow, important classes/methods and exact
source paths, followed by dependencies, configuration, running, tests and debugging.

Java and Spring Boot own telemetry collection, SLI/SLO calculations, budgets,
burn rates, anomalies, incident lifecycle and advisory recommendations. React
renders API results. PostgreSQL stores durable history; Prometheus stores metrics.
The [repository map](02-folder-structure.md) shows where every implemented module
lives. The [API contract](05-api.md) distinguishes implemented routes from optional
future extensions.
