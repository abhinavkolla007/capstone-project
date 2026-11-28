# Web application workflows

Open http://localhost:5173. Each page has a direct URL and supports browser Back,
Forward and reload. Live telemetry is selected by `?source=PROMETHEUS`; review
history remains explicitly labeled. No account receives administrator privileges
through public registration.

| Page | Working controls |
|---|---|
| `/signin` | Choose the Admin, SRE, or Developer sign-in console |
| `/signin/admin`, `/signin/sre`, `/signin/developer` | Dedicated role sign-in forms, password visibility, validation, and server-side account-role checks |
| `/signup` | Personal Developer registration with password confirmation, followed by Developer sign-in |
| `/` | Data-source selector, manual refresh, history range, service drill-down and incident navigation |
| `/services` | Search, health filter, clear filters, keyboard-accessible service rows, add-service navigation |
| `/services/{id}` | History range, JSON export, per-objective budgets, controlled demo faults, SLO generation and approval, recommendation review |
| `/objectives` | Service target list and navigation to target generation/approval |
| `/incidents` | Status/severity filters, incident detail filter, clear filter, acknowledgment, JSON export and linked services |
| `/recommendations` | Review-state filters, accept/dismiss actions and linked service investigations |
| `/settings` | Account details, monitoring links, service registration, user roles, assignment listing, assign/remove access |
| `/guide` | Product guide with navigation to each relevant workflow |

Administrators can select **Configure service** on a detail page to edit its name,
environment and description, pause/resume collection, and change reliability
policy. The metric label stays fixed to preserve historical continuity.

## Data and actions

The workspace refreshes service, alert and incident data every 15 seconds. Service
history also refreshes while open. Async responses are discarded after navigating
away or signing out, and session changes clear the previous user's data. Search
and health filters only affect the service catalog, not the fleet or incident
counts. Failed registration and policy submissions retain the user's input.

A mutation shows a pending state and blocks duplicate submissions. Backend errors
are displayed rather than converted to false success messages. Data-loading errors
include retry actions. Missing pages and inaccessible services have recovery links.

## Permissions

- Developers can inspect their assigned services and export visible measurements.
- SREs can generate/approve SLOs, run demo faults, acknowledge alerts, and review
  recommendations.
- Administrators can additionally register/edit services, change policies and
  manage roles/assignments. Changing your own role remains blocked by the server.

Accepting a recommendation records a review decision only. It does not scale,
restart or modify infrastructure. An alert resolves from healthy telemetry after
its configured recovery streak; acknowledgment is not resolution.

## Repeatable checks

```bash
npm --prefix frontend/reliability-dashboard test
npm --prefix frontend/reliability-dashboard run format:check
npm --prefix frontend/reliability-dashboard run build
```

Backend `WorkspaceWorkflowTest` covers persisted service updates, authorization,
assignment/revocation, policy validation, acknowledgment lifecycle and recommendation
review. The full backend suite includes PostgreSQL migration and ingestion checks.
See verification.md for the current executed results and remaining cloud limits.
