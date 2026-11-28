package com.cloudreliability.platform.service;

import com.cloudreliability.platform.alert.AlertService;
import com.cloudreliability.platform.anomaly.AnomalyDetectionService;
import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.errorbudget.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.sli.SLIService;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationService {
  private final CloudServiceRepository services;
  private final TelemetryMetricRepository telemetry;
  private final SloRepository slos;
  private final SloPolicyRepository policies;
  private final ReliabilityEvaluationRepository evaluations;
  private final SLIService sli;
  private final ErrorBudgetService budgets;
  private final BurnRateService burn;
  private final AlertService alerts;
  private final AnomalyDetectionService anomaly;

  public EvaluationService(
      CloudServiceRepository s,
      TelemetryMetricRepository t,
      SloRepository o,
      SloPolicyRepository p,
      ReliabilityEvaluationRepository e,
      SLIService sli,
      ErrorBudgetService b,
      BurnRateService burn,
      AlertService a,
      AnomalyDetectionService anomaly) {
    services = s;
    telemetry = t;
    slos = o;
    policies = p;
    evaluations = e;
    this.sli = sli;
    budgets = b;
    this.burn = burn;
    alerts = a;
    this.anomaly = anomaly;
  }

  @Transactional
  public void ingest(TelemetryMetric metric) {
    var service = services.lockById(metric.serviceId).orElseThrow();
    if (telemetry.existsByServiceIdAndSourceAndWindowEnd(
        service.id, metric.source, metric.windowEnd)) return;
    telemetry.save(metric);
    evaluate(service, metric);
  }

  public void evaluate(CloudService service, TelemetryMetric metric) {
    if (evaluations
        .findFirstByServiceIdOrderByCreatedAtDesc(service.id)
        .filter(e -> e.windowEnd.equals(metric.windowEnd))
        .isPresent()) return;
    var p = policies.findByServiceId(service.id).orElseGet(SloPolicy::new);
    var all =
        telemetry
            .findByServiceIdAndSourceAndWindowEndAfterOrderByWindowEndAsc(
                service.id, service.source, metric.windowEnd.minus(Duration.ofDays(30)))
            .stream()
            .filter(m -> !m.windowEnd.isAfter(metric.windowEnd))
            .toList();
    var current = sli.calculate(List.of(metric));
    var total = sli.calculate(all);
    var e = new ReliabilityEvaluation();
    e.serviceId = service.id;
    e.windowStart = metric.windowEnd.minus(Duration.ofDays(30));
    e.windowEnd = metric.windowEnd;
    e.quality = metric.quality;
    e.availability = current.availability();
    e.errorRate = current.errorRate();
    e.health = current.requests() == 0 ? "NO_DATA" : "HEALTHY";
    boolean missing = current.requests() == 0 || !"VALID".equals(metric.quality);
    alerts.evaluate(
        service,
        metric,
        "TELEMETRY",
        missing,
        "WARNING",
        "No complete request telemetry in the current window.",
        p.recoveryStreak);
    var targets = slos.findByServiceIdAndStatus(service.id, "ACTIVE");
    if (!targets.isEmpty()) {
      var s = targets.stream().filter(o -> o.kind.equals("AVAILABILITY")).findFirst().orElse(null);
      if (s != null) {
        e.sloId = s.id;
        if (total.requests() > 0) {
          var b = budgets.calculate(total.requests(), total.failures(), s.target);
          e.allowed = b.allowed();
          e.consumed = b.consumed();
          e.remaining = b.remaining();
          e.remainingPercent = b.remainingPercent();
        }
        var recent =
            sli.calculate(
                all.stream()
                    .filter(m -> m.windowEnd.isAfter(metric.windowEnd.minusSeconds(300)))
                    .toList());
        if (recent.requests() >= p.minRequests && !missing)
          e.burnRate = burn.calculate(recent.requests(), recent.failures(), s.target);
        if (e.burnRate != null) {
          boolean bad = e.burnRate >= p.warningBurn;
          String severity = e.burnRate >= p.criticalBurn ? "CRITICAL" : "WARNING";
          if (bad) e.health = severity;
          alerts.evaluate(
              service,
              metric,
              "BURN",
              bad,
              severity,
              String.format(
                  Locale.ROOT,
                  "5-minute burn %.2fx against %.2f%% availability target.",
                  e.burnRate,
                  s.target),
              p.recoveryStreak);
        }
        if (!missing && e.remaining != null && e.remaining < 0) {
          e.health = "CRITICAL";
          alerts.evaluate(
              service,
              metric,
              "BUDGET",
              true,
              "CRITICAL",
              "Observed request error budget is exhausted.",
              p.recoveryStreak);
        } else if (!missing)
          alerts.evaluate(
              service, metric, "BUDGET", false, "INFO", "Budget recovered", p.recoveryStreak);
      }
    }
    var latencyTarget = targets.stream().filter(o -> o.kind.equals("LATENCY")).findFirst();
    if (latencyTarget.isPresent() && !missing) {
      var target = latencyTarget.get();
      Double good =
          new com.cloudreliability.platform.sli.LatencySLIService()
              .good(List.of(metric), target.latencyThreshold);
      if (good != null && metric.requests > 0) {
        e.latencySuccess = Math.min(100, 100 * good / metric.requests);
        boolean violated = e.latencySuccess < target.target;
        alerts.evaluate(
            service,
            metric,
            "LATENCY_SLO",
            violated,
            "WARNING",
            "Latency SLI "
                + e.latencySuccess
                + "% against "
                + target.target
                + "% within "
                + target.latencyThreshold
                + " ms",
            p.recoveryStreak);
        if (violated && e.health.equals("HEALTHY")) e.health = "WARNING";
      }
    }
    var a =
        anomaly.detect(
            all.stream()
                .filter(m -> m.windowEnd.isAfter(metric.windowEnd.minusSeconds(3600)))
                .toList(),
            metric);
    if (!missing) {
      alerts.evaluate(
          service,
          metric,
          "LATENCY_ANOMALY",
          a.detected(),
          "WARNING",
          a.explanation(),
          p.recoveryStreak);
      if (a.detected() && e.health.equals("HEALTHY")) e.health = "WARNING";
    }
    evaluations.save(e);
    alerts.resolveRecoveredIncidents(service);
  }
}
