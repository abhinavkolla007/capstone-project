export const pages = [
  "Overview",
  "Services",
  "Objectives",
  "Incidents",
  "Recommendations",
  "Settings",
  "Guide",
];
export function readRoute(location) {
  const path = location.pathname.replace(/\/$/, "") || "/";
  const source =
    new URLSearchParams(location.search).get("source") === "PROMETHEUS"
      ? "PROMETHEUS"
      : "DEMO";
  const match = path.match(/^\/services\/([a-f0-9-]{36})$/i);
  if (match) return { page: "Services", selected: match[1], source };
  const page =
    path === "/"
      ? "Overview"
      : pages.find((p) => "/" + p.toLowerCase() === path);
  return { page: page || "Not found", selected: null, source };
}
export function routeURL(page, selected, source) {
  const path = selected
    ? `/services/${selected}`
    : page === "Overview"
      ? "/"
      : "/" + page.toLowerCase();
  return path + (source === "PROMETHEUS" ? "?source=PROMETHEUS" : "");
}
export function filterServices(services, source, search = "", health = "ALL") {
  return services.filter(
    (s) =>
      s.source === source &&
      `${s.name} ${s.metricName} ${s.environment}`
        .toLowerCase()
        .includes(search.toLowerCase()) &&
      (health === "ALL" || serviceState(s) === health),
  );
}
export function serviceState(s) {
  return !s.enabled
    ? "PAUSED"
    : s.stale
      ? "NO_DATA"
      : s.evaluation?.health || "NO_DATA";
}
export function metricRates(metric) {
  const valid =
    metric?.quality === "VALID" &&
    Number.isFinite(metric.requests) &&
    metric.requests > 0 &&
    Number.isFinite(metric.failures) &&
    metric.failures >= 0 &&
    metric.failures <= metric.requests;
  return {
    availability: valid
      ? (100 * (metric.requests - metric.failures)) / metric.requests
      : null,
    errorRate: valid ? (100 * metric.failures) / metric.requests : null,
  };
}
export function format(n, d = 2, suffix = "") {
  return n == null
    ? "—"
    : Number(n).toLocaleString(undefined, {
        maximumFractionDigits: d,
        minimumFractionDigits: d,
      }) + suffix;
}
export function errorMessage(e) {
  return (
    e.response?.data?.detail ||
    "Unable to complete the request. Check your connection and try again."
  );
}
