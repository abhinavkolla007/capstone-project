import { test } from "node:test";
import assert from "node:assert/strict";
import {
  readRoute,
  routeURL,
  filterServices,
  serviceState,
  format,
} from "./workflows.js";
test("deep links preserve service and source across reloads", () => {
  const id = "12345678-1234-1234-1234-123456789abc";
  const url = new URL(
    routeURL("Services", id, "PROMETHEUS"),
    "http://localhost",
  );
  assert.deepEqual(readRoute(url), {
    page: "Services",
    selected: id,
    source: "PROMETHEUS",
  });
  assert.equal(
    readRoute(new URL("http://localhost/missing")).page,
    "Not found",
  );
});
test("service search and health filters remain scoped to the selected data source", () => {
  const services = [
    {
      name: "Payment",
      metricName: "payment",
      environment: "local",
      source: "DEMO",
      enabled: true,
      stale: false,
      evaluation: { health: "HEALTHY" },
    },
    {
      name: "Payment",
      metricName: "payment-live",
      environment: "local",
      source: "PROMETHEUS",
      enabled: true,
      stale: true,
      evaluation: { health: "HEALTHY" },
    },
  ];
  assert.equal(filterServices(services, "DEMO", "PAY", "HEALTHY").length, 1);
  assert.equal(filterServices(services, "PROMETHEUS", "", "HEALTHY").length, 0);
  assert.equal(filterServices(services, "PROMETHEUS", "", "NO_DATA").length, 1);
  assert.equal(filterServices(services, "DEMO", "absent").length, 0);
});
test("paused services and missing numbers do not look healthy or quantified", () => {
  assert.equal(
    serviceState({
      enabled: false,
      stale: false,
      evaluation: { health: "HEALTHY" },
    }),
    "PAUSED",
  );
  assert.equal(format(null, 2, "%"), "—");
  assert.equal(format(0, 1, "×"), "0.0×");
});
import { metricRates } from "./workflows.js";

test("partial telemetry and missing failure counts never imply healthy availability", () => {
  for (const metric of [
    null,
    { quality: "PARTIAL", requests: 100, failures: 0 },
    { quality: "VALID", requests: 100, failures: null },
    { quality: "VALID", requests: 0, failures: 0 },
  ]) {
    assert.equal(metricRates(metric).availability, null);
  }
  assert.deepEqual(
    metricRates({ quality: "VALID", requests: 100, failures: 2 }),
    { availability: 98, errorRate: 2 },
  );
});
