package com.cloudreliability.platform.service;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.errorbudget.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.sli.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class BudgetQueryService {
  public record BudgetView(
      UUID sloId,
      String kind,
      String quality,
      Instant windowStart,
      Instant windowEnd,
      double coveragePercent,
      double observedRequests,
      Double allowed,
      Double consumed,
      Double remaining,
      Double remainingPercent,
      Double burnRate,
      int burnWindowMinutes) {}

  private final TelemetryMetricRepository telemetry;
  private final SloRepository slos;
  private final SLIService sli;
  private final LatencySLIService latency;
  private final ErrorBudgetService budgets;
  private final BurnRateService burn;

  public BudgetQueryService(
      TelemetryMetricRepository telemetry,
      SloRepository slos,
      SLIService sli,
      LatencySLIService latency,
      ErrorBudgetService budgets,
      BurnRateService burn) {
    this.telemetry = telemetry;
    this.slos = slos;
    this.sli = sli;
    this.latency = latency;
    this.budgets = budgets;
    this.burn = burn;
  }

  public List<BudgetView> calculate(CloudService service, UUID requestedSlo) {
    var objectives =
        slos.findByServiceIdAndStatus(service.id, "ACTIVE").stream()
            .filter(s -> requestedSlo == null || s.id.equals(requestedSlo))
            .toList();
    if (requestedSlo != null && objectives.isEmpty()) throw ApiException.notFound();
    Instant end =
        telemetry
            .findFirstByServiceIdAndSourceOrderByWindowEndDesc(service.id, service.source)
            .map(m -> m.windowEnd)
            .orElse(Instant.now());
    List<BudgetView> results = new ArrayList<>();
    for (var slo : objectives) {
      Instant start = end.minus(Duration.ofDays(slo.windowDays));
      var samples =
          telemetry
              .findByServiceIdAndSourceAndWindowEndAfterOrderByWindowEndAsc(
                  service.id, service.source, start)
              .stream()
              .filter(
                  m ->
                      !m.windowStart.isBefore(start)
                          && !m.windowEnd.isAfter(end)
                          && "VALID".equals(m.quality))
              .toList();
      var counts = sli.calculate(samples);
      double coverage =
          Math.min(
              100,
              100
                  * samples.stream()
                      .mapToDouble(
                          m ->
                              Duration.between(m.windowStart, m.windowEnd).toSeconds()
                                  * m.coverage
                                  / 100)
                      .sum()
                  / (slo.windowDays * 86400.0));
      Double good =
          slo.kind.equals("LATENCY")
              ? latency.good(samples, slo.latencyThreshold)
              : counts.requests() - counts.failures();
      String quality = coverage >= 99.9 ? "VALID" : "PARTIAL";
      if (end.isBefore(Instant.now().minusSeconds(180))) quality = "STALE";
      if (counts.requests() == 0 || good == null) {
        results.add(
            new BudgetView(
                slo.id, slo.kind, "NO_DATA", start, end, coverage, 0, null, null, null, null, null,
                5));
        continue;
      }
      double bad = Math.max(0, counts.requests() - Math.min(good, counts.requests()));
      var budget = budgets.calculate(counts.requests(), bad, slo.target);
      var recent =
          samples.stream().filter(m -> m.windowEnd.isAfter(end.minusSeconds(300))).toList();
      var recentCounts = sli.calculate(recent);
      Double recentGood =
          slo.kind.equals("LATENCY")
              ? latency.good(recent, slo.latencyThreshold)
              : recentCounts.requests() - recentCounts.failures();
      Double rate =
          recentGood == null || recentCounts.requests() == 0 || quality.equals("STALE")
              ? null
              : burn.calculate(
                  recentCounts.requests(),
                  Math.max(
                      0, recentCounts.requests() - Math.min(recentGood, recentCounts.requests())),
                  slo.target);
      results.add(
          new BudgetView(
              slo.id,
              slo.kind,
              quality,
              start,
              end,
              coverage,
              counts.requests(),
              budget.allowed(),
              budget.consumed(),
              budget.remaining(),
              budget.remainingPercent(),
              rate,
              5));
    }
    return results;
  }
}
