# Implemented repository structure

```text
cloudproject/
├── backend/reliability-platform/
│   ├── pom.xml, Dockerfile
│   └── src/
│       ├── main/java/com/cloudreliability/platform/
│       │   ├── config/          # Bootstrap, metadata, UTC clock
│       │   ├── controller/      # Authentication, reliability, operations, cloud, demo
│       │   ├── dto/             # Explicit API projections
│       │   ├── entity/          # JPA models
│       │   ├── repository/      # Spring Data repositories
│       │   ├── security/        # JWT, BCrypt, current-role and assignment checks
│       │   ├── service/         # Auth, evaluation, queries, demo, retention
│       │   ├── telemetry/       # Prometheus API and scheduled collection
│       │   ├── sli/, slo/       # Request/histogram analysis and target generation
│       │   ├── errorbudget/     # Budget and burn formulas
│       │   ├── anomaly/         # Baseline deviation detector
│       │   ├── alert/           # Alert and incident lifecycle
│       │   ├── recommendation/  # Evidence-based investigation advice
│       │   ├── cloud/           # Optional AWS and Kubernetes read adapters
│       │   └── exception/       # Consistent error responses
│       ├── main/resources/db/migration/
│       └── test/                # Formula, MVC/security, PostgreSQL tests
├── frontend/reliability-dashboard/
│   ├── src/main.jsx, src/style.css
│   ├── package.json, package-lock.json, vite.config.js
│   └── Dockerfile, nginx.conf
├── services/
│   ├── pom.xml, Dockerfile
│   ├── common/src/              # Explainable shared demo implementation/tests
│   ├── user-service/pom.xml     # Independent executable JAR
│   ├── order-service/pom.xml
│   ├── payment-service/pom.xml
│   └── load-generator/LoadGenerator.java
├── monitoring/
│   ├── opentelemetry/collector.yml
│   ├── prometheus/prometheus.yml
│   └── grafana/{dashboards,provisioning}/
├── docker-compose.yml
├── kubernetes/                  # App/monitoring/RBAC/ingress/workload manifests
├── terraform/                   # Optional AWS infrastructure
├── .github/workflows/           # Test/build/publish and reviewed deploy
├── scripts/                     # Secret initializer, startup, smoke and K8s deploy
├── docs/                        # Architecture, APIs, runbooks, evidence, Postman
└── .local/                      # Ignored credentials, caches and local build logs
```

The single backend is intentionally modular rather than a fleet of microservices
for individual arithmetic operations. The three independent demo processes share
small source files to avoid maintaining three almost-identical instrumentation
implementations. Java owns all telemetry/reliability logic; Node is only used for
frontend builds and local setup/test utilities.
