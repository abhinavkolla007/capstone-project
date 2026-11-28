import ExportButton from "./ExportButton";
import { useEffect, useState } from "react";
import {
  CheckCircle2,
  Download,
  ExternalLink,
  LoaderCircle,
  Settings,
  ShieldCheck,
} from "lucide-react";
import { format as fmt, errorMessage } from "../workflows";

export function Panel({ title, subtitle, children, right }) {
  return (
    <section className="panel">
      <div className="panel-title">
        <div>
          <h2>{title}</h2>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {right}
      </div>
      {children}
    </section>
  );
}
export function Feedback({ error }) {
  return error ? (
    <div role="alert" className="auth-error section-message">
      {error}
    </div>
  ) : null;
}
export function Loading() {
  return (
    <div className="empty" role="status">
      <LoaderCircle size={24} className="spin" />
      Loading workspace data…
    </div>
  );
}
export function useResource(api, path, revision = 0) {
  const [result, setResult] = useState({
    data: null,
    error: "",
    loading: true,
    path,
  });
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setResult({ data: null, error: "", loading: true, path });
    api
      .get(path, { signal: controller.signal })
      .then((r) => setResult({ data: r.data, error: "", loading: false, path }))
      .catch((e) => {
        if (!controller.signal.aborted)
          setResult({
            data: null,
            error: errorMessage(e),
            loading: false,
            path,
          });
      });
    return () => controller.abort();
  }, [api, path, revision, retry]);
  return {
    ...(result.path === path
      ? result
      : { data: null, error: "", loading: true }),
    retry: () => setRetry((x) => x + 1),
  };
}
export function ResourceState({ resource, children }) {
  if (resource.loading) return <Loading />;
  if (resource.error)
    return (
      <div className="settings-body">
        <Feedback error={resource.error} />
        <button className="small-button" onClick={resource.retry}>
          Try again
        </button>
      </div>
    );
  return children;
}

export function ServiceEditor({ api, service, action, busy, onSaved }) {
  return (
    <Panel
      title="Service configuration"
      subtitle="The telemetry label stays fixed so existing history remains connected."
    >
      <form
        className="settings-form"
        onSubmit={async (e) => {
          e.preventDefault();
          const form = e.currentTarget;
          const data = Object.fromEntries(new FormData(form));
          data.enabled = form.elements.enabled.checked;
          if (
            await action(
              () => api.put(`/services/${service.id}`, data),
              "Service configuration saved.",
            )
          )
            onSaved?.();
        }}
      >
        <label>
          Service name
          <input
            name="name"
            required
            maxLength={100}
            defaultValue={service.name}
          />
        </label>
        <label>
          Environment
          <input
            name="environment"
            required
            maxLength={40}
            defaultValue={service.environment}
          />
        </label>
        <label className="span-two">
          Description
          <textarea
            name="description"
            maxLength={255}
            defaultValue={service.description || ""}
          />
        </label>
        <label className="checkbox-label">
          <input
            name="enabled"
            type="checkbox"
            defaultChecked={service.enabled}
          />
          Collect telemetry
        </label>
        <button className="primary" disabled={busy}>
          Save service
        </button>
      </form>
      <p className="form-note">
        Pausing collection retains existing history and alerts. The monitored
        application continues running.
      </p>
    </Panel>
  );
}

export function PolicyEditor({ api, serviceId, action, busy }) {
  const resource = useResource(api, `/services/${serviceId}/policy`);
  return (
    <Panel
      title="Reliability policy"
      subtitle="Set the evidence requirements and alert thresholds for this service."
    >
      <ResourceState resource={resource}>
        {resource.data && (
          <form
            key={JSON.stringify(resource.data)}
            className="settings-form"
            onSubmit={async (e) => {
              e.preventDefault();
              const data = Object.fromEntries(
                [...new FormData(e.currentTarget)].map(([k, v]) => [
                  k,
                  Number(v),
                ]),
              );
              if (
                await action(
                  () => api.put(`/services/${serviceId}/policy`, data),
                  "Reliability policy saved.",
                )
              )
                resource.retry();
            }}
          >
            <label>
              Default history
              <select
                name="historyDays"
                defaultValue={resource.data.historyDays}
              >
                {[7, 15, 30].map((d) => (
                  <option key={d} value={d}>
                    {d} days
                  </option>
                ))}
              </select>
            </label>
            {[
              [
                "safetyMargin",
                "Availability safety margin (percentage points)",
                0.001,
                5,
                0.001,
              ],
              ["warningBurn", "Warning burn rate", 1, 100, 0.1],
              ["criticalBurn", "Critical burn rate", 1, 1000, 0.1],
              ["minRequests", "Minimum requests", 1, 10000000, 1],
              ["minCoverage", "Minimum history coverage (%)", 50, 100, 0.1],
              ["recoveryStreak", "Healthy windows before recovery", 1, 20, 1],
            ].map(([name, label, min, max, step]) => (
              <label key={name}>
                {label}
                <input
                  name={name}
                  type="number"
                  required
                  min={min}
                  max={max}
                  step={step}
                  defaultValue={resource.data[name]}
                />
              </label>
            ))}
            <button className="primary" disabled={busy}>
              Save policy
            </button>
          </form>
        )}
      </ResourceState>
    </Panel>
  );
}

export function BudgetPanel({ api, serviceId, revision }) {
  const resource = useResource(api, `/error-budget/${serviceId}`, revision);
  return (
    <Panel
      title="Budgets by objective"
      subtitle="Request-based budgets show the data coverage used in each calculation."
    >
      <ResourceState resource={resource}>
        {resource.data?.length ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  {[
                    "Objective",
                    "Data quality",
                    "Coverage",
                    "Allowed failures",
                    "Consumed",
                    "Remaining",
                    "Recent burn",
                  ].map((t) => (
                    <th key={t}>{t}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {resource.data.map((b) => (
                  <tr key={b.sloId}>
                    <td>{b.kind}</td>
                    <td>{b.quality}</td>
                    <td>{fmt(b.coveragePercent, 1, "%")}</td>
                    <td>{fmt(b.allowed, 1)}</td>
                    <td>{fmt(b.consumed, 1)}</td>
                    <td>{fmt(b.remaining, 1)}</td>
                    <td>{fmt(b.burnRate, 2, "×")}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="settings-body">
            Approve an objective to start tracking its error budget.
          </p>
        )}
      </ResourceState>
    </Panel>
  );
}

export function People({ api, services, action, busy }) {
  const users = useResource(api, "/users");
  const [selected, setSelected] = useState("");
  return (
    <Panel
      title="People & permissions"
      subtitle="Select a person to view, assign, or remove their service access."
    >
      <ResourceState resource={users}>
        <div className="settings-body">
          <label>
            Team member
            <select
              aria-label="Team member"
              value={selected}
              onChange={(e) => setSelected(e.target.value)}
            >
              <option value="">Choose a user…</option>
              {users.data?.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.email} · {u.role}
                </option>
              ))}
            </select>
          </label>
        </div>
        {selected && users.data && (
          <Person
            key={selected}
            api={api}
            user={users.data.find((u) => u.id === selected)}
            services={services}
            action={action}
            busy={busy}
            reload={users.retry}
          />
        )}
      </ResourceState>
    </Panel>
  );
}
function Person({ api, user, services, action, busy, reload }) {
  const assigned = useResource(api, `/users/${user.id}/assignments`);
  const [role, setRole] = useState(user.role);
  const [service, setService] = useState("");
  return (
    <div className="settings-body">
      <form
        className="inline-form"
        onSubmit={async (e) => {
          e.preventDefault();
          if (
            await action(
              () => api.put(`/users/${user.id}/role`, { role }),
              "Role updated.",
            )
          )
            reload();
        }}
      >
        <label>
          Role
          <select
            aria-label="User role"
            value={role}
            onChange={(e) => setRole(e.target.value)}
          >
            <option>DEVELOPER</option>
            <option>SRE</option>
            <option>ADMIN</option>
          </select>
        </label>
        <button className="small-button" disabled={busy || role === user.role}>
          Save role
        </button>
      </form>
      <p>
        Administrators and SREs can view all services. Developer access follows
        the assignments below.
      </p>
      <ResourceState resource={assigned}>
        <form
          className="inline-form"
          onSubmit={async (e) => {
            e.preventDefault();
            if (
              await action(
                () => api.put(`/services/${service}/assignments/${user.id}`),
                "Service access assigned.",
              )
            ) {
              setService("");
              assigned.retry();
            }
          }}
        >
          <select
            aria-label="Service to assign"
            required
            value={service}
            onChange={(e) => setService(e.target.value)}
          >
            <option value="">Choose a service…</option>
            {services
              .filter((s) => !assigned.data?.includes(s.id))
              .map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
          </select>
          <button className="small-button" disabled={busy || !service}>
            Assign service
          </button>
        </form>
        {assigned.data?.length ? (
          <ul className="assignment-list">
            {assigned.data.map((id) => (
              <li key={id}>
                <span>{services.find((s) => s.id === id)?.name || id}</span>
                <button
                  className="small-button"
                  disabled={busy}
                  onClick={async () => {
                    if (
                      await action(
                        () =>
                          api.delete(`/services/${id}/assignments/${user.id}`),
                        "Service access removed.",
                      )
                    )
                      assigned.retry();
                  }}
                >
                  Remove access
                </button>
              </li>
            ))}
          </ul>
        ) : (
          <p>No services assigned yet.</p>
        )}
      </ResourceState>
    </div>
  );
}

export function SettingsPage({
  api,
  user,
  services,
  action,
  busy,
  openService,
}) {
  return (
    <>
      <Panel title="Your account" subtitle="Your personal workspace identity">
        <div className="settings-body">
          <p>
            <strong>{user.email}</strong> · {user.role}
          </p>
          <p>
            Sessions last one hour. Use Sign out in the sidebar when you finish.
          </p>
        </div>
      </Panel>
      <Panel
        title="Observability tools"
        subtitle="Open the local monitoring applications in another tab."
      >
        <div className="settings-body tool-links">
          <a href="http://localhost:9090" target="_blank" rel="noreferrer">
            Prometheus <ExternalLink size={14} />
          </a>
          <a href="http://localhost:3001" target="_blank" rel="noreferrer">
            Grafana <ExternalLink size={14} />
          </a>
        </div>
      </Panel>
      {user.role === "ADMIN" && (
        <>
          <Panel
            title="Register a service"
            subtitle="Connect a service using its existing OpenTelemetry service label."
          >
            <form
              className="settings-form"
              onSubmit={async (e) => {
                e.preventDefault();
                const form = e.currentTarget;
                const data = Object.fromEntries(new FormData(form));
                let created;
                if (
                  await action(async () => {
                    created = (await api.post("/services", data)).data;
                  }, "Service registered.")
                ) {
                  form.reset();
                  openService(created);
                }
              }}
            >
              <label>
                Display name
                <input name="name" required maxLength={100} />
              </label>
              <label>
                Metric name
                <input
                  name="metricName"
                  required
                  pattern="[a-z][a-z0-9-]{1,60}"
                  placeholder="my-service"
                />
              </label>
              <label>
                Environment
                <input
                  name="environment"
                  required
                  maxLength={40}
                  defaultValue="local"
                />
              </label>
              <label>
                Description
                <input name="description" maxLength={255} />
              </label>
              <button className="primary" disabled={busy}>
                Register service
              </button>
            </form>
          </Panel>
          <People {...{ api, services, action, busy }} />
        </>
      )}
    </>
  );
}

export function RecommendationList({
  items,
  services,
  action,
  api,
  busy,
  allowed,
  openService,
}) {
  return items.length ? (
    items.map((r) => (
      <article className="recommendation" key={r.id}>
        <ShieldCheck className="advice-icon" size={40} />
        <div>
          <h3>{r.possibleCause}</h3>
          {openService && (
            <button
              className="text-button"
              onClick={() =>
                openService(services.find((s) => s.id === r.serviceId))
              }
            >
              {services.find((s) => s.id === r.serviceId)?.name}
            </button>
          )}
          <p>{r.evidence}</p>
          <strong>{r.action}</strong>
          <small>
            {r.confidence} evidence confidence · {r.status}
          </small>
          {allowed && r.status === "NEW" && (
            <div className="inline-form">
              <button
                className="small-button"
                disabled={busy}
                onClick={() =>
                  action(
                    () =>
                      api.put(`/recommendations/${r.id}/review`, {
                        status: "ACCEPTED",
                      }),
                    "Recommendation accepted.",
                  )
                }
              >
                Accept recommendation
              </button>
              <button
                className="small-button"
                disabled={busy}
                onClick={() =>
                  action(
                    () =>
                      api.put(`/recommendations/${r.id}/review`, {
                        status: "DISMISSED",
                      }),
                    "Recommendation dismissed.",
                  )
                }
              >
                Dismiss
              </button>
            </div>
          )}
        </div>
      </article>
    ))
  ) : (
    <div className="empty">
      <CheckCircle2 />
      <p>No recommendations match this view.</p>
    </div>
  );
}
export function RecommendationsPage({ api, services, revision, ...props }) {
  const [items, setItems] = useState([]),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(true),
    [status, setStatus] = useState("NEW"),
    [retry, setRetry] = useState(0);
  const ids = services.map((s) => s.id).join(",");
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setItems([]);
    setError("");
    Promise.all(
      services.map((s) =>
        api.get(`/recommendations/${s.id}`, { signal: controller.signal }),
      ),
    )
      .then((all) => setItems(all.flatMap((r) => r.data)))
      .catch((e) => {
        if (!controller.signal.aborted) setError(errorMessage(e));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [api, ids, revision, retry]);
  return (
    <Panel
      title="Recommendations"
      subtitle="Review suggested investigations; accepting a recommendation does not change infrastructure."
      right={
        <select
          aria-label="Recommendation status"
          value={status}
          onChange={(e) => setStatus(e.target.value)}
        >
          <option value="ALL">All recommendations</option>
          <option value="NEW">Needs review</option>
          <option value="ACCEPTED">Accepted</option>
          <option value="DISMISSED">Dismissed</option>
        </select>
      }
    >
      <Feedback error={error} />
      {error && (
        <button className="small-button" onClick={() => setRetry((x) => x + 1)}>
          Try again
        </button>
      )}
      {loading ? (
        <Loading />
      ) : (
        <RecommendationList
          items={items.filter((r) => status === "ALL" || r.status === status)}
          services={services}
          api={api}
          {...props}
        />
      )}
    </Panel>
  );
}

export function IncidentsPage({
  alerts,
  incidents,
  services,
  api,
  action,
  busy,
  allowed,
  openService,
}) {
  const [status, setStatus] = useState("ACTIVE"),
    [severity, setSeverity] = useState("ALL"),
    [incident, setIncident] = useState("");
  const rows = alerts.filter(
    (a) =>
      (status === "ALL" || status === "ACTIVE"
        ? status === "ALL" || a.status !== "RESOLVED"
        : a.status === status) &&
      (severity === "ALL" || a.severity === severity) &&
      (!incident || a.incidentId === incident),
  );
  return (
    <>
      <Panel
        title="Alert inbox"
        subtitle="Acknowledgment records your response. Healthy telemetry resolves alerts separately."
        right={
          <ExportButton name="reliability-alerts.json" data={rows}>
            Export alerts
          </ExportButton>
        }
      >
        <div className="filter-bar">
          <select
            aria-label="Alert status"
            value={status}
            onChange={(e) => setStatus(e.target.value)}
          >
            {[
              ["ACTIVE", "Active"],
              ["ALL", "All statuses"],
              ["OPEN", "Open"],
              ["ACKNOWLEDGED", "Acknowledged"],
              ["RESOLVED", "Resolved"],
            ].map(([v, l]) => (
              <option key={v} value={v}>
                {l}
              </option>
            ))}
          </select>
          <select
            aria-label="Alert severity"
            value={severity}
            onChange={(e) => setSeverity(e.target.value)}
          >
            <option value="ALL">All severities</option>
            <option>INFO</option>
            <option>WARNING</option>
            <option>CRITICAL</option>
          </select>
          {incident && (
            <button className="small-button" onClick={() => setIncident("")}>
              Clear incident filter
            </button>
          )}
          <span>{rows.length} alerts</span>
        </div>
        {rows.map((a) => (
          <article className="alert-row" key={a.id}>
            <span className={`badge ${a.severity.toLowerCase()}`}>
              {a.severity}
            </span>
            <div>
              <strong>{a.message}</strong>
              <p>
                {a.status} · {new Date(a.lastSeen).toLocaleString()}
              </p>
              <p>{a.evidence}</p>
              <button
                className="text-button"
                onClick={() =>
                  openService(services.find((s) => s.id === a.serviceId))
                }
              >
                Open {services.find((s) => s.id === a.serviceId)?.name}
              </button>
            </div>
            {allowed && a.status === "OPEN" && (
              <button
                className="small-button"
                disabled={busy}
                onClick={() =>
                  action(
                    () => api.put(`/alerts/${a.id}/acknowledge`),
                    "Alert acknowledged.",
                  )
                }
              >
                Acknowledge
              </button>
            )}
          </article>
        ))}
        {!rows.length && (
          <div className="empty">
            <CheckCircle2 />
            <p>No alerts match your filters.</p>
          </div>
        )}
      </Panel>
      <Panel
        title="Incident history"
        subtitle="Open an incident to inspect its related alert evidence."
      >
        {[...incidents]
          .sort((a, b) => new Date(b.startedAt) - new Date(a.startedAt))
          .map((i) => (
            <button
              className="objective-row"
              key={i.id}
              onClick={() => {
                setIncident(i.id);
                setStatus("ALL");
                setSeverity("ALL");
                window.scrollTo({ top: 0, behavior: "smooth" });
              }}
            >
              <div>
                <strong>{i.title}</strong>
                <p>
                  {new Date(i.startedAt).toLocaleString()} ·{" "}
                  {alerts.filter((a) => a.incidentId === i.id).length} alerts
                </p>
              </div>
              <span className={`badge ${i.status.toLowerCase()}`}>
                {i.status}
              </span>
              <span>View details →</span>
            </button>
          ))}
        {!incidents.length && (
          <p className="settings-body">
            No incidents recorded for these services.
          </p>
        )}
      </Panel>
    </>
  );
}
export function Guide({ navigate }) {
  return (
    <>
      <Panel
        title="Get started"
        subtitle="A short guide to your reliability workspace."
      >
        <div className="guide-grid">
          {[
            [
              "1. Connect your services",
              "Administrators register instrumented services in Settings, then assign developers to the services they own.",
              "Settings",
            ],
            [
              "2. Explore the measurements",
              "Choose Live telemetry for actual requests or Review data for the labeled synthetic demonstration.",
              "Services",
            ],
            [
              "3. Set an objective",
              "Generate a proposal from history, review the explanation, then approve it. Sparse live history is rejected.",
              "Objectives",
            ],
            [
              "4. Investigate and respond",
              "Open an incident, acknowledge its alert, and review the supporting recommendation.",
              "Incidents",
            ],
          ].map(([title, description, page]) => (
            <article key={title}>
              <h3>{title}</h3>
              <p>{description}</p>
              <button className="small-button" onClick={() => navigate(page)}>
                Open {page}
              </button>
            </article>
          ))}
        </div>
      </Panel>
      <Panel title="Understand the signals">
        <div className="settings-body">
          <p>
            <strong>SLI:</strong> what the service actually delivered.{" "}
            <strong>SLO:</strong> the approved target.
          </p>
          <p>
            <strong>Error budget:</strong> the permitted failed requests.{" "}
            <strong>Burn rate:</strong> how quickly that allowance is consumed.
          </p>
          <p>
            No traffic or stale measurements are shown as missing data, not
            successful availability. A spent rolling budget remains spent after
            a fault stops.
          </p>
          <p>
            Fault scenarios last up to five minutes. Only the bundled demo
            services support them. Recommendations suggest investigations; they
            never automatically modify infrastructure.
          </p>
        </div>
      </Panel>
    </>
  );
}
