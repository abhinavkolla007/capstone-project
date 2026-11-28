import React, { useState, useEffect, useCallback, useRef } from "react";
import { createRoot } from "react-dom/client";
import axios from "axios";
import {
  Activity,
  Layers,
  LayoutDashboard,
  Server,
  Target,
  ShieldAlert,
  Settings,
  ArrowUpRight,
  ArrowLeft,
  RefreshCw,
  ChevronRight,
  LogOut,
  Check,
  Clock,
  Radio,
  FlaskConical,
  Search,
  Plus,
  CheckCircle2,
  AlertTriangle,
  ArrowRight,
  ExternalLink,
  BookOpen,
  Lightbulb,
  Download,
} from "lucide-react";
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from "recharts";
import "./style.css";
import AuthPages from "./AuthPages";
import { isAuthPath } from "./authRoutes";
import ExportButton from "./components/ExportButton";
import {
  readRoute,
  routeURL,
  filterServices,
  serviceState,
  metricRates,
} from "./workflows";
import {
  SettingsPage,
  ServiceEditor,
  PolicyEditor,
  BudgetPanel,
  IncidentsPage,
  RecommendationsPage,
  RecommendationList,
  Guide,
  Loading,
} from "./components/WorkspaceTools";
const api = axios.create({ baseURL: "/api", timeout: 15000 });
api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem("token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});
const fmt = (n, d = 2) =>
  n == null
    ? "—"
    : Number(n).toLocaleString(undefined, {
        maximumFractionDigits: d,
        minimumFractionDigits: d,
      });
const date = (t) =>
  t
    ? new Date(t).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
    : "—";
const state = serviceState;
function Badge({ status }) {
  return (
    <span className={`badge ${status?.toLowerCase()}`}>
      <i />
      {status?.replaceAll("_", " ")}
    </span>
  );
}
function Empty({ children }) {
  return (
    <div className="empty">
      <Layers size={28} />
      <p>{children}</p>
    </div>
  );
}
function Chart({
  data,
  metric = "availability",
  color = "#568573",
  height = 220,
}) {
  return (
    <ResponsiveContainer width="100%" height={height}>
      <AreaChart data={data}>
        <defs>
          <linearGradient id={`fill-${metric}`} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={color} stopOpacity={0.19} />
            <stop offset="100%" stopColor={color} stopOpacity={0} />
          </linearGradient>
        </defs>
        <CartesianGrid
          strokeDasharray="3 5"
          vertical={false}
          stroke="#e7eaed"
        />
        <XAxis
          dataKey="time"
          tickFormatter={date}
          tick={{ fontSize: 10, fill: "#7c8592" }}
          axisLine={false}
          tickLine={false}
          minTickGap={40}
        />
        <YAxis
          tickFormatter={(v) =>
            Number(v).toFixed(metric === "availability" ? 1 : 0)
          }
          domain={metric === "availability" ? [90, 100] : ["auto", "auto"]}
          tick={{ fontSize: 10, fill: "#7c8592" }}
          axisLine={false}
          tickLine={false}
          width={42}
        />
        <Tooltip
          labelFormatter={date}
          formatter={(v) => fmt(v)}
          contentStyle={{
            border: "1px solid #e3e8eb",
            borderRadius: 8,
            fontSize: 12,
          }}
        />
        <Area
          type="monotone"
          dataKey={metric}
          stroke={color}
          fill={`url(#fill-${metric})`}
          strokeWidth={2}
          connectNulls={false}
        />
      </AreaChart>
    </ResponsiveContainer>
  );
}
function Logo() {
  return (
    <div className="logo">
      <span>
        <Layers size={23} />
      </span>
      stratum<span className="logo-dot">®</span>
    </div>
  );
}
function App() {
  const [user, setUser] = useState(null),
    [checking, setChecking] = useState(true),
    [page, setPage] = useState(() => readRoute(window.location).page),
    [services, setServices] = useState([]),
    [alerts, setAlerts] = useState([]),
    [incidents, setIncidents] = useState([]),
    [source, setSource] = useState(() => readRoute(window.location).source),
    [selected, setSelected] = useState(
      () => readRoute(window.location).selected,
    ),
    [detail, setDetail] = useState({ history: [], slos: [], advice: [] }),
    [hours, setHours] = useState(24),
    [notice, setNotice] = useState(""),
    [busy, setBusy] = useState(false),
    [updated, setUpdated] = useState(null),
    [search, setSearch] = useState("");
  const [health, setHealth] = useState("ALL"),
    [revision, setRevision] = useState(0),
    [loading, setLoading] = useState(true),
    [dataError, setDataError] = useState(""),
    [detailError, setDetailError] = useState(""),
    [detailLoading, setDetailLoading] = useState(false),
    [editing, setEditing] = useState(false);
  const sessionVersion = useRef(0),
    detailVersion = useRef(0),
    mutation = useRef(false),
    refreshVersion = useRef(0);
  function route(p, id = null, src = source, replace = false) {
    const url = routeURL(p, id, src);
    window.history[replace ? "replaceState" : "pushState"]({}, "", url);
    setPage(p);
    setSelected(id);
    setSource(src);
    setSearch("");
    setHealth("ALL");
    setEditing(false);
    setNotice("");
    window.scrollTo(0, 0);
  }
  function openService(service) {
    if (service) route("Services", service.id, service.source);
  }
  useEffect(() => {
    const sync = () => {
      const r = readRoute(window.location);
      setPage(r.page);
      setSelected(r.selected);
      setSource(r.source);
      setSearch("");
      setHealth("ALL");
      setEditing(false);
    };
    window.addEventListener("popstate", sync);
    return () => window.removeEventListener("popstate", sync);
  }, []);
  useEffect(() => {
    if (user)
      document.title = (selected ? "Service details" : page) + " — Stratum";
  }, [page, selected, user]);
  useEffect(() => {
    if (!sessionStorage.getItem("token")) {
      setChecking(false);
      return;
    }
    api
      .get("/auth/me")
      .then((r) => {
        setUser(r.data);
        if (isAuthPath(window.location.pathname))
          route("Overview", null, source, true);
      })
      .catch(() => sessionStorage.removeItem("token"))
      .finally(() => setChecking(false));
  }, []);
  const logout = () => {
    sessionVersion.current++;
    detailVersion.current++;
    refreshVersion.current++;
    sessionStorage.removeItem("token");
    window.history.replaceState({}, "", "/signin");
    setUser(null);
    setServices([]);
    setAlerts([]);
    setIncidents([]);
    setDetail({ history: [], slos: [], advice: [] });
    setSelected(null);
    setPage("Overview");
    setSource("DEMO");
    setSearch("");
    setNotice("");
    setDataError("");
    setDetailError("");
    setLoading(true);
  };
  useEffect(() => {
    const id = api.interceptors.response.use(
      (r) => r,
      (e) => {
        if (
          e.response?.status === 401 &&
          !e.config?.url?.startsWith("/auth/") &&
          e.config?.headers?.Authorization ===
            `Bearer ${sessionStorage.getItem("token")}`
        )
          logout();
        return Promise.reject(e);
      },
    );
    return () => api.interceptors.response.eject(id);
  }, []);
  const report = (e) => {
    if (e.response?.status === 401) {
      logout();
      return;
    }
    setNotice(
      e.response?.data?.detail ||
        "Request failed. Check backend connectivity and try again.",
    );
  };
  const refresh = useCallback(async () => {
    if (!user) return;
    const version = ++refreshVersion.current;
    try {
      const [s, a, i, me] = await Promise.all([
        api.get("/services"),
        api.get("/alerts"),
        api.get("/incidents"),
        api.get("/auth/me"),
      ]);
      if (version !== refreshVersion.current) return;
      setServices(s.data);
      setAlerts(a.data);
      setIncidents(i.data);
      setUser((old) => (old?.role === me.data.role ? old : me.data));
      setUpdated(new Date());
      setDataError("");
    } catch (e) {
      if (version === refreshVersion.current) {
        setDataError(
          e.response?.data?.detail ||
            "Could not refresh the workspace. Please try again.",
        );
        throw e;
      }
    } finally {
      if (version === refreshVersion.current) setLoading(false);
    }
  }, [user?.id, user?.role]);
  useEffect(() => {
    refresh().catch(() => {});
    const id = setInterval(() => refresh().catch(() => {}), 15000);
    return () => {
      clearInterval(id);
      refreshVersion.current++;
    };
  }, [refresh]);
  const scopedServices = filterServices(services, source);
  const visible = filterServices(
    services,
    source,
    page === "Services" ? search : "",
    page === "Services" ? health : "ALL",
  );
  const chartService = user
    ? selected || (page === "Overview" ? scopedServices[0]?.id : null)
    : null;
  const loadDetail = useCallback(async () => {
    const version = ++detailVersion.current;
    if (!chartService) {
      setDetail({ history: [], slos: [], advice: [] });
      setDetailLoading(false);
      return;
    }
    setDetailLoading(true);
    setDetailError("");
    setDetail({ history: [], slos: [], advice: [] });
    try {
      const [h, s, a] = await Promise.all([
        api.get(`/telemetry/${chartService}/history?hours=${hours}`),
        api.get(`/slo/${chartService}`),
        api.get(`/recommendations/${chartService}`),
      ]);
      if (version !== detailVersion.current) return;
      setDetail({
        history: h.data.map((m) => ({
          ...m,
          ...metricRates(m),
        })),
        slos: s.data,
        advice: a.data,
      });
    } catch (e) {
      if (version === detailVersion.current)
        setDetailError(
          e.response?.data?.detail ||
            "Could not load service details. Try Refresh.",
        );
    } finally {
      if (version === detailVersion.current) setDetailLoading(false);
    }
  }, [chartService, hours, user?.id]);
  useEffect(() => {
    loadDetail();
    return () => {
      detailVersion.current++;
    };
  }, [loadDetail, revision, updated]);
  async function action(fn, message) {
    if (mutation.current) return false;
    mutation.current = true;
    setBusy(true);
    setNotice("");
    const version = sessionVersion.current;
    try {
      await fn();
      if (version !== sessionVersion.current) return false;
      setNotice(message);
      setRevision((v) => v + 1);
      try {
        await refresh();
      } catch {}
      return true;
    } catch (e) {
      if (version === sessionVersion.current) report(e);
      return false;
    } finally {
      mutation.current = false;
      setBusy(false);
    }
  }
  function navigate(p) {
    route(p);
  }
  function signedIn(account) {
    sessionVersion.current++;
    setUser(account);
    setLoading(true);
    const destination = readRoute(window.location);
    route(
      destination.page === "Not found" ? "Overview" : destination.page,
      destination.selected,
      destination.source,
      true,
    );
  }
  if (checking) return <div className="loading">Opening workspace…</div>;
  if (!user) return <AuthPages api={api} onLogin={signedIn} />;
  const current = services.find((s) => s.id === selected),
    allowed = user.role !== "DEVELOPER";
  const scopedAlerts = alerts.filter((a) =>
    scopedServices.some((s) => s.id === a.serviceId),
  );
  const healthy = visible.filter((s) => state(s) === "HEALTHY").length,
    critical = visible.filter((s) => state(s) === "CRITICAL").length;
  const valid = visible.filter(
    (s) =>
      s.enabled && !s.stale && metricRates(s.telemetry).availability != null,
  );
  const n = valid.reduce((x, s) => x + s.telemetry.requests, 0),
    f = valid.reduce((x, s) => x + s.telemetry.failures, 0);
  const active = scopedAlerts.filter((a) => a.status !== "RESOLVED");
  const table = (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>SERVICE</th>
            <th>HEALTH</th>
            <th>AVAILABILITY</th>
            <th>P95 LATENCY</th>
            <th>ERROR BUDGET</th>
            <th>BURN RATE</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {visible.map((s) => (
            <tr
              key={s.id}
              onClick={() => openService(s)}
              tabIndex={0}
              onKeyDown={(e) => {
                if (e.key === "Enter" || e.key === " ") {
                  e.preventDefault();
                  openService(s);
                }
              }}
            >
              <td>
                <div className="service-name">
                  <span className="service-icon">
                    <Server size={17} />
                  </span>
                  <div>
                    <strong>{s.name.replace(" · Review", "")}</strong>
                    <small>
                      {s.environment} / {s.metricName}
                    </small>
                  </div>
                </div>
              </td>
              <td>
                <Badge status={state(s)} />
              </td>
              <td>
                {s.stale ? "—" : fmt(s.evaluation?.availability, 3) + "%"}
              </td>
              <td>{s.stale ? "—" : fmt(s.telemetry?.p95, 0) + " ms"}</td>
              <td>
                <div className="budget-cell">
                  <span>{fmt(s.evaluation?.remainingPercent, 1)}%</span>
                  <div className="track">
                    <i
                      style={{
                        width: `${Math.max(0, Math.min(100, s.evaluation?.remainingPercent || 0))}%`,
                      }}
                    />
                  </div>
                </div>
              </td>
              <td className={(s.evaluation?.burnRate || 0) > 2 ? "red" : ""}>
                {s.stale ? "—" : fmt(s.evaluation?.burnRate, 1) + "×"}
              </td>
              <td>
                <ChevronRight size={16} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {!visible.length && (
        <Empty>
          {search || health !== "ALL"
            ? "No services match your filters. Clear the search or change the health filter."
            : user.role === "DEVELOPER"
              ? "Your account is ready. Ask your administrator to assign services in Settings → People & permissions."
              : source === "DEMO"
                ? "No review dataset is enabled. Select Live telemetry to view assigned services."
                : "No services available. An administrator can register or assign services."}
        </Empty>
      )}
    </div>
  );
  return (
    <div className="app">
      <aside className="sidebar">
        <Logo />
        <div className="workspace">
          <span className="workspace-icon">C</span>
          <div>
            Cloud workspace<small>Local environment</small>
          </div>
        </div>
        <span className="nav-label">WORKSPACE</span>
        <nav>
          {[
            [LayoutDashboard, "Overview"],
            [Server, "Services"],
            [Target, "Objectives"],
            [ShieldAlert, "Incidents"],
            [Lightbulb, "Recommendations"],
            [Settings, "Settings"],
            [BookOpen, "Guide"],
          ].map(([Icon, p]) => (
            <button
              aria-label={p}
              title={p}
              className={page === p ? "active" : ""}
              key={p}
              onClick={() => navigate(p)}
            >
              <Icon size={18} />
              {p}
              {p === "Incidents" && active.length > 0 && <b>{active.length}</b>}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="stack-note">
            <Radio size={17} />
            <strong>Observable by design</strong>
            <p>
              OpenTelemetry → Prometheus
              <br />→ Java reliability engine
            </p>
          </div>
          <button
            className="profile"
            onClick={logout}
            title="Sign out"
            aria-label="Sign out"
          >
            <span>{user.email[0].toUpperCase()}</span>
            <div>
              {user.email.split("@")[0]}
              <small>{user.role}</small>
            </div>
            <LogOut size={16} />
          </button>
        </div>
      </aside>
      <div className="main">
        <header>
          <div className="breadcrumb">
            Workspace <ChevronRight size={13} /> <strong>{page}</strong>
            {current && (
              <>
                <ChevronRight size={13} />
                {current.name}
              </>
            )}
          </div>
          <div className="header-right">
            <span className="live-dot" /> Local workspace{" "}
            <span className="avatar">{user.email[0].toUpperCase()}</span>
          </div>
        </header>
        <main>
          <div className="page-title">
            <div>
              <div className="eyebrow">RELIABILITY CONTROL CENTER</div>
              <h1>
                {current
                  ? current.name.replace(" · Review", "")
                  : page === "Overview"
                    ? "Reliability overview"
                    : page}
              </h1>
              <p>
                {current
                  ? "Understand the signals. Act on the evidence."
                  : "A clear view of your services, their objectives, and what needs attention."}
              </p>
            </div>
            <div className="toolbar">
              <select
                aria-label="Data source"
                value={source}
                onChange={(e) => route(page, null, e.target.value)}
              >
                <option value="DEMO">Review data</option>
                <option value="PROMETHEUS">Live telemetry</option>
              </select>
              <button
                className="icon-button"
                aria-label="Refresh"
                onClick={() =>
                  action(() => Promise.resolve(), "Data refreshed.")
                }
                disabled={busy}
              >
                <RefreshCw size={17} />
              </button>
            </div>
          </div>
          {source === "DEMO" && (
            <div className="demo-banner">
              <FlaskConical size={16} />
              <span>
                <strong>Review environment</strong> — synthetic history for
                learning and controlled demonstrations. Live metrics are
                available separately.
              </span>
            </div>
          )}
          {notice && (
            <div className="notice" role="status">
              {notice}
              <button
                aria-label="Dismiss notification"
                onClick={() => setNotice("")}
              >
                ×
              </button>
            </div>
          )}
          {dataError && (
            <div className="auth-error" role="alert">
              {dataError}
              <button
                className="small-button"
                onClick={() => action(refresh, "Data refreshed.")}
              >
                Retry
              </button>
            </div>
          )}
          {detailError && (
            <div className="auth-error" role="alert">
              {detailError}
              <button className="small-button" onClick={loadDetail}>
                Retry details
              </button>
            </div>
          )}
          {loading ? (
            <Loading />
          ) : selected && !current ? (
            <section className="panel">
              <Empty>
                This service is unavailable or is not assigned to your account.
              </Empty>
              <button
                className="small-button section-message"
                onClick={() => navigate("Services")}
              >
                Back to services
              </button>
            </section>
          ) : page === "Not found" ? (
            <section className="panel">
              <Empty>This page does not exist.</Empty>
              <button
                className="small-button section-message"
                onClick={() => navigate("Overview")}
              >
                Back to overview
              </button>
            </section>
          ) : current ? (
            <>
              <button
                className="back text-button"
                onClick={() => navigate("Services")}
              >
                <ArrowLeft size={14} /> All services
              </button>
              <div className="detail-top">
                <Badge status={state(current)} />
                <span>
                  {current.source} · Updated {date(current.telemetry?.time)}
                </span>
                {allowed &&
                  current.enabled &&
                  (current.source === "DEMO" ||
                    [
                      "user-service",
                      "order-service",
                      "payment-service",
                    ].includes(current.metricName)) && (
                    <select
                      disabled={busy}
                      aria-label="Inject controlled fault"
                      defaultValue=""
                      onChange={(e) => {
                        const mode = e.target.value;
                        if (mode)
                          action(
                            () =>
                              api.post(`/demo/services/${current.id}/fault`, {
                                mode,
                              }),
                            "Scenario updated. Allow a collection window (about 60 seconds) for new data.",
                          );
                        e.target.value = "";
                      }}
                    >
                      <option value="" disabled>
                        Run a controlled scenario
                      </option>
                      <option value="normal">Restore normal operation</option>
                      <option value="errors">HTTP failures</option>
                      <option value="latency">High latency</option>
                      <option value="database">Database delay</option>
                      <option value="cpu">CPU pressure</option>
                      <option value="memory">Memory pressure</option>
                    </select>
                  )}
              </div>
              <div className="stats">
                {[
                  [
                    "Availability",
                    current.stale
                      ? "—"
                      : fmt(current.evaluation?.availability, 3) + "%",
                    "Latest observed window",
                  ],
                  [
                    "P95 latency",
                    current.stale
                      ? "—"
                      : fmt(current.telemetry?.p95, 0) + " ms",
                    "Request duration",
                  ],
                  [
                    "Error budget",
                    fmt(current.evaluation?.remainingPercent, 1) + "%",
                    "Observed requests · 30-day range",
                  ],
                  [
                    "Burn rate",
                    current.stale
                      ? "—"
                      : fmt(current.evaluation?.burnRate, 1) + "×",
                    "Five-minute observation",
                  ],
                ].map(([label, value, note]) => (
                  <Stat key={label} {...{ label, value, note }} />
                ))}
              </div>
              <div className="filter-bar">
                <label>
                  History range{" "}
                  <select
                    aria-label="Detail history range"
                    value={hours}
                    onChange={(e) => setHours(Number(e.target.value))}
                  >
                    <option value={1}>Last hour</option>
                    <option value={24}>Last 24 hours</option>
                    <option value={168}>Last 7 days</option>
                  </select>
                </label>
                <ExportButton
                  name={current.metricName + "-telemetry.json"}
                  data={detail.history}
                  disabled={detailLoading || !!detailError}
                >
                  Export telemetry
                </ExportButton>
                {user.role === "ADMIN" && (
                  <button
                    className="small-button"
                    onClick={() => setEditing(!editing)}
                  >
                    {editing ? "Close configuration" : "Configure service"}
                  </button>
                )}
              </div>
              {editing && user.role === "ADMIN" && (
                <>
                  <ServiceEditor
                    key={current.id}
                    api={api}
                    service={current}
                    action={action}
                    busy={busy}
                  />
                  <PolicyEditor
                    api={api}
                    serviceId={current.id}
                    action={action}
                    busy={busy}
                  />
                </>
              )}
              {detailLoading && (
                <div role="status" className="form-note">
                  Updating service history…
                </div>
              )}
              <section className="panel">
                <PanelTitle
                  title="Service signals"
                  subtitle="Availability and latency over time"
                />
                <div className="dual-chart">
                  <div>
                    <h4>Availability (%)</h4>
                    <Chart data={detail.history} />
                  </div>
                  <div>
                    <h4>P95 latency (ms)</h4>
                    <Chart data={detail.history} metric="p95" color="#7188b7" />
                  </div>
                </div>
              </section>
              <div className="two-columns">
                <section className="panel">
                  <PanelTitle
                    title="Resource utilization"
                    subtitle="CPU and memory as reported by the source"
                  />
                  <div className="legend">
                    <i />
                    CPU <i style={{ background: "#8d81b8" }} />
                    Memory
                  </div>
                  <ResponsiveContainer width="100%" height={210}>
                    <LineChart data={detail.history}>
                      <CartesianGrid vertical={false} stroke="#eee" />
                      <XAxis
                        dataKey="time"
                        tickFormatter={date}
                        minTickGap={60}
                        tick={{ fontSize: 10 }}
                      />
                      <YAxis
                        domain={[0, 100]}
                        width={30}
                        tick={{ fontSize: 10 }}
                      />
                      <Tooltip labelFormatter={date} />
                      <Line dataKey="cpu" stroke="#568573" dot={false} />
                      <Line dataKey="memory" stroke="#8d81b8" dot={false} />
                    </LineChart>
                  </ResponsiveContainer>
                </section>
                <section className="panel">
                  <PanelTitle
                    title="Objectives"
                    subtitle="Historical evidence, reviewed by an operator"
                  />
                  <Objectives
                    key={current.id}
                    {...{ detail, current, allowed, action, busy }}
                  />
                </section>
              </div>
              <BudgetPanel
                api={api}
                serviceId={current.id}
                revision={revision}
              />
              <section className="panel">
                <PanelTitle
                  title="Possible causes & recommendations"
                  subtitle="Supporting evidence suggests investigation; it does not establish causation."
                />
                <RecommendationList
                  items={detail.advice}
                  api={api}
                  services={services}
                  {...{ action, busy, allowed }}
                />
              </section>
            </>
          ) : page === "Overview" ? (
            <>
              <div className="stats">
                <Stat
                  label="Monitored services"
                  value={visible.length.toString().padStart(2, "0")}
                  note={`${healthy} healthy · ${critical} critical`}
                  icon={<Server size={18} />}
                />
                <Stat
                  label="Fleet availability"
                  value={n ? fmt((100 * (n - f)) / n, 3) + "%" : "—"}
                  note="Weighted by observed requests"
                  icon={<Activity size={18} />}
                />
                <Stat
                  label="Healthy services"
                  value={`${healthy} / ${visible.length}`}
                  note="Fresh telemetry within objectives"
                  icon={<CheckCircle2 size={18} />}
                />
                <Stat
                  label="Active alerts"
                  value={active.length.toString().padStart(2, "0")}
                  note={`${active.filter((a) => a.severity === "CRITICAL").length} require immediate attention`}
                  icon={<ShieldAlert size={18} />}
                />
              </div>
              <div className="overview-grid">
                <section className="panel">
                  <PanelTitle
                    title="Reliability trend"
                    subtitle={visible[0]?.name || "Select a service to inspect"}
                    right={
                      <select
                        aria-label="History range"
                        value={hours}
                        onChange={(e) => setHours(Number(e.target.value))}
                      >
                        <option value={1}>Last hour</option>
                        <option value={24}>Last 24 hours</option>
                        <option value={168}>Last 7 days</option>
                      </select>
                    }
                  />
                  {detail.history.length ? (
                    <>
                      <div className="chart-summary">
                        {fmt(visible[0]?.evaluation?.availability, 3)}
                        <span>% availability</span>
                        <div className="legend">
                          <i />
                          Observed availability
                        </div>
                      </div>
                      <Chart data={detail.history} />
                    </>
                  ) : (
                    <Empty>
                      Waiting for telemetry. Live collection needs traffic and
                      at least two scrapes.
                    </Empty>
                  )}
                </section>
                <section className="panel attention">
                  <PanelTitle
                    title="Needs attention"
                    subtitle={`${active.length} active reliability signals`}
                  />
                  {active.slice(0, 3).map((a) => (
                    <button
                      key={a.id}
                      className="attention-item"
                      onClick={() =>
                        openService(services.find((s) => s.id === a.serviceId))
                      }
                    >
                      <span
                        className={`severity-line ${a.severity.toLowerCase()}`}
                      />
                      <div>
                        <small>
                          {a.severity} · {date(a.lastSeen)}
                        </small>
                        <strong>
                          {services
                            .find((s) => s.id === a.serviceId)
                            ?.name.replace(" · Review", "")}
                        </strong>
                        <p>{a.message}</p>
                      </div>
                      <ArrowUpRight size={15} />
                    </button>
                  ))}
                  {!active.length && (
                    <Empty>No active alerts in this environment.</Empty>
                  )}
                  <button
                    className="text-button all-incidents"
                    onClick={() => navigate("Incidents")}
                  >
                    View incident center <ArrowRight size={14} />
                  </button>
                </section>
              </div>
              <section className="panel">
                <PanelTitle
                  title="Service health"
                  subtitle="Your reliability objectives, at a glance"
                  right={
                    <button
                      className="text-button"
                      onClick={() => navigate("Services")}
                    >
                      All services <ArrowUpRight size={14} />
                    </button>
                  }
                />
                {table}
              </section>
              <div className="bottom-note">
                <CheckCircle2 size={14} /> Every recommendation is backed by
                measurements. Infrastructure changes remain under your control.
                <span>Updated {updated?.toLocaleTimeString()}</span>
              </div>
            </>
          ) : page === "Services" ? (
            <>
              <div className="filter-bar">
                <select
                  aria-label="Service health filter"
                  value={health}
                  onChange={(e) => setHealth(e.target.value)}
                >
                  <option value="ALL">All health statuses</option>
                  {["HEALTHY", "WARNING", "CRITICAL", "NO_DATA", "PAUSED"].map(
                    (h) => (
                      <option key={h}>{h}</option>
                    ),
                  )}
                </select>
                <button
                  className="small-button"
                  onClick={() => {
                    setSearch("");
                    setHealth("ALL");
                  }}
                >
                  Clear filters
                </button>
                {user.role === "ADMIN" && (
                  <button
                    className="primary"
                    onClick={() => navigate("Settings")}
                  >
                    Add service
                  </button>
                )}
                <span>{visible.length} services</span>
              </div>
              <section className="panel">
                <PanelTitle
                  title="Service catalog"
                  subtitle="Select a service to explore telemetry, objectives, and recommendations"
                  right={
                    <label className="search">
                      <Search size={15} />
                      <input
                        aria-label="Find a service"
                        placeholder="Find a service"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                      />
                    </label>
                  }
                />
                {table}
              </section>
            </>
          ) : page === "Objectives" ? (
            <section className="panel">
              <PanelTitle
                title="Service-level objectives"
                subtitle="Targets are generated from historical data and activated by an operator."
              />
              {!visible.length && (
                <Empty>
                  No services in this environment. Choose another source or ask
                  an administrator for access.
                </Empty>
              )}
              {visible.map((s) => (
                <button
                  className="objective-row"
                  key={s.id}
                  onClick={() => openService(s)}
                >
                  <Target size={22} />
                  <div>
                    <strong>{s.name}</strong>
                    <p>
                      {s.slo
                        ? `${fmt(s.slo.target)}% availability · ${s.slo.windowDays}-day budget window`
                        : "No approved objective. Collect sufficient history to generate a proposal."}
                    </p>
                  </div>
                  <Badge status={s.slo ? "ACTIVE" : "NO_DATA"} />
                  <ChevronRight size={16} />
                </button>
              ))}
            </section>
          ) : page === "Incidents" ? (
            <IncidentsPage
              key={source}
              alerts={scopedAlerts}
              incidents={incidents.filter((i) =>
                scopedServices.some((s) => s.id === i.serviceId),
              )}
              services={scopedServices}
              {...{ api, action, busy, allowed, openService }}
            />
          ) : page === "Recommendations" ? (
            <RecommendationsPage
              api={api}
              services={scopedServices}
              revision={revision}
              {...{ action, busy, allowed, openService }}
            />
          ) : page === "Guide" ? (
            <Guide navigate={navigate} />
          ) : (
            <SettingsPage
              {...{ api, user, services, action, busy, openService }}
            />
          )}
          <footer>
            STRATUM{" "}
            <span>AI-Driven Cloud Reliability & SLO Automation Platform</span>
            <span>Java-powered. Evidence-led.</span>
          </footer>
        </main>
      </div>
    </div>
  );
}
function Stat({ label, value, note, icon }) {
  return (
    <section className="stat">
      <div>
        {label}
        {icon}
      </div>
      <strong>{value}</strong>
      <small>{note}</small>
    </section>
  );
}
function PanelTitle({ title, subtitle, right }) {
  return (
    <div className="panel-title">
      <div>
        <h2>{title}</h2>
        <p>{subtitle}</p>
      </div>
      {right}
    </div>
  );
}
function Objectives({ detail, current, allowed, action, busy }) {
  const [days, setDays] = useState(30),
    [kind, setKind] = useState("AVAILABILITY"),
    [review, setReview] = useState(false);
  return (
    <div className="objectives">
      <div className="objective-value">
        {current.slo ? fmt(current.slo.target) + "%" : "Not configured"}
        <span>Availability target</span>
      </div>
      {allowed && (
        <div className="inline-form">
          <select
            disabled={busy}
            aria-label="Objective type"
            value={kind}
            onChange={(e) => setKind(e.target.value)}
          >
            <option value="AVAILABILITY">Availability</option>
            <option value="LATENCY">Latency</option>
          </select>
          <select
            disabled={busy}
            aria-label="Training days"
            value={days}
            onChange={(e) => setDays(Number(e.target.value))}
          >
            {[7, 15, 30].map((d) => (
              <option key={d} value={d}>
                {d} days of history
              </option>
            ))}
          </select>
          <button
            className="small-button"
            disabled={busy}
            onClick={() =>
              action(
                () =>
                  api.post(`/slo/generate/${current.id}`, {
                    historyDays: days,
                    kind,
                    useReviewBaseline: review,
                  }),
                "SLO proposal generated. Review the explanation before approving.",
              )
            }
          >
            Generate target
          </button>
        </div>
      )}
      {allowed && current.source === "PROMETHEUS" && (
        <label className="review-choice">
          <input
            type="checkbox"
            checked={review}
            onChange={(e) => setReview(e.target.checked)}
          />{" "}
          Use synthetic review history for this live demonstration
        </label>
      )}
      {detail.slos.map((s) => (
        <div className="proposal" key={s.id}>
          <div>
            <strong>
              {fmt(s.target)}%{" "}
              {s.kind === "LATENCY"
                ? `within ${s.latencyThreshold} ms`
                : "availability"}
            </strong>
            <Badge status={s.status} />
          </div>
          <p>{s.explanation}</p>
          {s.status === "PROPOSED" && allowed && (
            <button
              className="small-button"
              disabled={busy}
              onClick={() =>
                action(
                  () => api.put(`/slo/${current.id}/${s.id}/approve`),
                  "Objective approved. New evaluations will use this target.",
                )
              }
            >
              Approve objective
            </button>
          )}
        </div>
      ))}
    </div>
  );
}
class WorkspaceErrorBoundary extends React.Component {
  state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  render() {
    return this.state.failed ? (
      <div className="loading">
        <section>
          <h1>Unable to display this page</h1>
          <p>Please reload the workspace to try again.</p>
          <button className="primary" onClick={() => window.location.reload()}>
            Reload workspace
          </button>
        </section>
      </div>
    ) : (
      this.props.children
    );
  }
}
createRoot(document.getElementById("root")).render(
  <WorkspaceErrorBoundary>
    <App />
  </WorkspaceErrorBoundary>,
);
