# Phase 1 — Java and Spring Boot foundation (historical)

This describes the original foundation milestone. Its version/commands are historical. Use the root README and docs/09-platform-guide.md to run the completed platform.

## Before implementation

**What:** a runnable Java 21 HTTP backend with a status endpoint, health probes,
validated configuration, predictable error responses, and automated tests.

**Why:** later telemetry and reliability modules need a stable application to
run in. Building this foundation first isolates Java/build/configuration problems
from database, observability, and algorithm problems.

**How:** Spring Boot starts embedded Tomcat, discovers controllers and services,
binds validated configuration, and serializes a response record to JSON.
The controller delegates to a service. Actuator supplies process health.

**Architecture position:** the Spring Boot Backend and REST API boxes. No
telemetry, SLO, authentication, or database capability is claimed in this phase.

**Required files:** all Java paths below start at
`/Users/ganesh/Desktop/cloudproject/backend/reliability-platform/src/main/java/com/cloudreliability/platform/`.
The full source is present in the repository rather than partial snippets.

## Important classes and methods

| File | Explanation |
|---|---|
| `ReliabilityPlatformApplication.java` | `main()` starts Spring; `@SpringBootApplication` enables auto-configuration and component scanning; configuration scanning finds our properties record |
| `config/PlatformProperties.java` | Binds `platform.*`; `@NotBlank` and `@Size` fail startup on invalid metadata. A record is an immutable data carrier whose accessors Java creates |
| `config/TimeConfiguration.java` | `platformClock()` supplies a UTC `Clock`; tests can use a fixed clock instead of depending on wall time |
| `dto/PlatformStatusResponse.java` | Public response shape; it contains no domain entity, password, or connection information |
| `service/PlatformStatusService.java` | Constructor injection makes dependencies explicit; `getStatus()` builds metadata with the current UTC timestamp and actual implemented phase |
| `controller/PlatformController.java` | `status()` maps GET `/api/platform/status` and delegates; no business calculations in HTTP code |
| `exception/GlobalExceptionHandler.java` | `handleExceptionInternal()` normalizes MVC errors while retaining their status and headers; `handleUnexpected()` logs unexpected failures and returns a generic 500; `problem()` adds a UTC timestamp to `ProblemDetail` |

There is no repository layer yet because status does not access persisted data.
Phase 2 introduces entities/repositories for real persistence rather than an
in-memory service catalog that might be confused with PostgreSQL.

## Build dependencies

File: `/Users/ganesh/Desktop/cloudproject/backend/reliability-platform/pom.xml`.

| Dependency/plugin | Why it is required |
|---|---|
| Spring Boot parent 3.5.16 | Aligns library/plugin versions and Maven defaults |
| `spring-boot-starter-web` | Spring MVC REST controllers, Jackson JSON, embedded Tomcat |
| `spring-boot-starter-validation` | Jakarta validation and Hibernate Validator for configuration and future request DTOs |
| `spring-boot-starter-actuator` | Standard health, liveness and readiness endpoints |
| `spring-boot-configuration-processor` (optional) | Generates IDE metadata for custom configuration |
| `spring-boot-starter-test` (test scope) | JUnit 5, Spring Test/MockMvc, AssertJ and Mockito test support |
| `spring-boot-maven-plugin` | Runs the app and packages an executable JAR with dependencies |

JPA, the PostgreSQL driver, Security/JWT, and telemetry exporters are added in
their phases. This avoids starting a database before Phase 2 or implying JWT
protection exists in Phase 1. No Lombok or separate Python service is used.

## Configuration

File: `/Users/ganesh/Desktop/cloudproject/backend/reliability-platform/src/main/resources/application.yml`.

- `spring.application.name` is the application's stable internal name.
- `server.address` defaults to localhost; `SERVER_ADDRESS` overrides it.
- `server.port` defaults to 8080; `SERVER_PORT` overrides it.
- Graceful shutdown allows up to 20 seconds to finish in-flight requests.
- `platform.version` comes from Maven resource filtering, keeping it aligned with
  the artifact version. Run a Maven build before an IDE run to filter resources.
- `PLATFORM_ENVIRONMENT` changes the reported environment label, not security.
- Only Actuator health is exposed. Health does not show component details.
- Default error handling suppresses stack traces, messages, and binding values.

## Run and test

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
cd /Users/ganesh/Desktop/cloudproject/backend/reliability-platform
mvn verify
java -jar target/reliability-platform-0.1.0-SNAPSHOT.jar
```

In a second terminal:

```bash
curl -i http://127.0.0.1:8080/api/platform/status
curl -i http://127.0.0.1:8080/actuator/health
curl -i http://127.0.0.1:8080/actuator/health/liveness
curl -i http://127.0.0.1:8080/actuator/health/readiness
curl -i http://127.0.0.1:8080/api/missing
curl -i -X POST http://127.0.0.1:8080/api/platform/status
curl -i http://127.0.0.1:8080/actuator/env
```

Expected codes in order: **200, 200, 200, 200, 404, 405, 404**. The status response
includes `FOUNDATION`; health includes `UP`. Unsupported methods return a problem
response with an `Allow` header. Internal Actuator endpoints remain unavailable.
Stop with Ctrl+C. No database state or cloud resources are created.

Import `docs/postman/phase-1.postman_collection.json` from the repository root.
Its `baseUrl` variable defaults to localhost and each request has a status check.

## Automated test responsibilities

- `PlatformStatusServiceTest`: configuration fields and deterministic UTC timestamp.
- `PlatformPropertiesTest`: valid binding and startup rejection of blank metadata.
- `PlatformApiTest`: full application context with MockMvc; database-free startup,
  status, health/probes, 404, 405/Allow, non-exposed endpoints, and 406.
- `GlobalExceptionHandlerTest`: unexpected-error sanitization and request-body
  validation using a test-only controller; no diagnostic routes are added to production.

`mvn verify` also builds the runnable JAR. Reports are in
`backend/reliability-platform/target/surefire-reports/`.

## Common errors and debugging

| Symptom | Cause and fix |
|---|---|
| `release version 21 not supported` or unsupported class version | Maven is using Java 11/17; inspect `mvn -version`, set JAVA_HOME to JDK 21, and check the IDE Maven runner |
| Parent POM/dependency download failure | Maven Central is unreachable; check network/proxy permissions and retry the same pinned build; do not randomly downgrade libraries |
| Port already in use | Use `SERVER_PORT=8081 mvn spring-boot:run`; update curl/Postman base URL |
| Configuration bind/validation failure | Check `platform.*` and environment overrides for empty/oversized values |
| Endpoint 404 | Only `/api/platform/status` and health are implemented; service/telemetry APIs belong to later phases |
| Health UP but no service metrics | UP means this backend is running; telemetry collection is not implemented yet |
| `.env` changes do nothing | Export variables in the shell/IDE; Spring does not load `.env` automatically |
| Connection refused | Check startup logs and address/port; the server binds to localhost by default |
| Literal `@project.version@` in IDE run | Run Maven resource processing/build and use the module's compiled resources |

To debug, place a breakpoint in `PlatformController.status()`, then step into
`PlatformStatusService.getStatus()`. Inspect the bound properties and injected
clock. Read server logs for unexpected failures; clients should not receive their
internal exception text. The next implementation phase is PostgreSQL persistence.
