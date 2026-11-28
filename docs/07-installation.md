# Installation

## Run the complete application

Install Docker Desktop (with Docker Compose) and Node.js 24. Start Docker Desktop,
open a terminal in the project folder, and run:

```bash
./scripts/start-local.sh
```

Open http://localhost:5173/signin. The initializer creates random local credentials
in `.env` and an owner-readable `.local/access.txt`. Use its Admin credentials in
`/signin/admin`. Personal signup creates Developer accounts. An Admin assigns
services or promotes another account to SRE/Admin in Settings.

Do not copy the blank `.env.example` over your working `.env`. It documents the
required variable names; the initializer generates usable values for a fresh setup.
Existing credentials and database volumes are preserved across restarts.

The dashboard uses port 5173, backend 8081, PostgreSQL 5433, Prometheus 9090, and
Grafana 3001. All are bound to localhost. Java/Maven and Terraform are not needed
for a Docker-only run. Expect network access for the first image/dependency build.

## Optional host development

| Tool | Purpose |
|---|---|
| Java 21 and Maven | Build/test the backend and demo services |
| Node.js 24 and npm | Build/test or develop the React frontend |
| Python 3 | Source packaging, cleanup, and inventory checks |
| kubectl with a local cluster | Optional Kubernetes deployment |
| Terraform | Optional AWS configuration validation and deployment |

On macOS, select an installed Java 21 JDK before using Maven:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
mvn -version
```

On Linux/Windows, set `JAVA_HOME` to your Java 21 installation. Backend database
integration tests use disposable PostgreSQL containers and require Docker. On
Docker Desktop for Mac, set `DOCKER_HOST=unix://$HOME/.docker/run/docker.sock` if
Testcontainers cannot discover the daemon.

See [the runbook](09-platform-guide.md) for host server environment variables,
[deployment](10-deployment.md) for Kubernetes and AWS, and
[maintenance](12-maintenance.md) for restoring dependencies after cleanup.

## Stop and resume

`docker compose stop` preserves all data. Resume with
`docker compose --profile load up -d`. The load generator is bounded to one hour;
restart it when more demonstration traffic is needed. Avoid `down -v` on your
normal workspace: that command deletes database and monitoring volumes.
