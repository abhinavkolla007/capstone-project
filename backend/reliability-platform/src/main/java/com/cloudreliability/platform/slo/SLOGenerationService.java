package com.cloudreliability.platform.slo;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.sli.SLIService;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SLOGenerationService {
  private final TelemetryMetricRepository telemetry;
  private final SloRepository slos;
  private final SloPolicyRepository policies;
  private final CloudServiceRepository services;
  private final SLIService sli;
  private final Clock clock;

  public SLOGenerationService(
      TelemetryMetricRepository t,
      SloRepository s,
      SloPolicyRepository p,
      CloudServiceRepository services,
      SLIService sli,
      Clock clock) {
    telemetry = t;
    slos = s;
    policies = p;
    this.services = services;
    this.sli = sli;
    this.clock = clock;
  }

  @Transactional
  public Slo generate(CloudService service, int days) {
    return generate(service, days, "AVAILABILITY");
  }

  @Transactional
  public Slo generate(CloudService service, int days, String kind) {
    if (!List.of("AVAILABILITY", "LATENCY").contains(kind))
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid objective kind.");
    if (!List.of(7, 15, 30).contains(days))
      throw new ApiException(HttpStatus.BAD_REQUEST, "History must be 7, 15 or 30 days.");
    Instant end = Instant.now(clock), start = end.minus(Duration.ofDays(days));
    var data =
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
    var p = policies.findByServiceId(service.id).orElseGet(SloPolicy::new);
    var values = sli.calculate(data);
    double covered =
        data.stream()
            .mapToDouble(
                m -> Duration.between(m.windowStart, m.windowEnd).toSeconds() * m.coverage / 100)
            .sum();
    if (data.size() < 5
        || values.requests() < p.minRequests
        || covered / (days * 86400.0) * 100 < p.minCoverage)
      throw new ApiException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          "Insufficient history or coverage. Collect the selected period, or use a clearly labeled"
              + " review dataset.");
    double target = recommendTarget(values.availability(), p.safetyMargin);
    var s = new Slo();
    s.serviceId = service.id;
    s.kind = "AVAILABILITY";
    s.target = target;
    s.trainingSource = service.source;
    s.trainingStart = start;
    s.trainingEnd = end;
    s.sampleCount = data.size();
    s.explanation =
        String.format(
            Locale.ROOT,
            "%s history: %,d intervals over %d days, weighted availability %.4f%%. Subtract %.3f"
                + " percentage points of safety margin and round down to recommend %.2f%%. This is"
                + " statistical guidance, not a trained ML prediction.",
            service.source,
            data.size(),
            days,
            values.availability(),
            p.safetyMargin,
            target);
    if (kind.equals("LATENCY")) {
      Double threshold =
          new com.cloudreliability.platform.sli.LatencySLIService().recommendThreshold(data);
      if (threshold == null)
        throw new ApiException(
            HttpStatus.UNPROCESSABLE_ENTITY, "Not enough histogram evidence for a latency target.");
      s.kind = "LATENCY";
      s.target = 95;
      s.latencyThreshold = threshold;
      s.explanation =
          "Merged historical histogram: recommend 95% of requests within "
              + threshold
              + " ms, adding headroom to the observed P95 and selecting an instrumented bucket"
              + " boundary. Source: "
              + service.source;
    }
    return slos.save(s);
  }

  @Transactional
  public Slo generateFromReview(CloudService live, int days, String kind) {
    var review =
        services.findAll().stream()
            .filter(
                s ->
                    s.source.equals("DEMO")
                        && s.metricName.equals("review-" + live.metricName.replace("-service", "")))
            .findFirst()
            .orElseThrow(
                () ->
                    new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "No matching review dataset is available."));
    var proposal = generate(review, days, kind);
    proposal.serviceId = live.id;
    proposal.explanation =
        "DEMONSTRATION BASELINE: synthetic history from "
            + review.name
            + ". This is not a production-calibrated target. "
            + proposal.explanation;
    return slos.save(proposal);
  }

  public double recommendTarget(double availability, double margin) {
    return Math.max(
        90,
        Math.min(
            99.99,
            java.math.BigDecimal.valueOf(availability)
                .subtract(java.math.BigDecimal.valueOf(margin))
                .setScale(2, java.math.RoundingMode.FLOOR)
                .doubleValue()));
  }

  @Transactional
  public Slo approve(UUID serviceId, UUID id, UUID user) {
    services.lockById(serviceId).orElseThrow(ApiException::notFound);
    var s =
        slos.findById(id)
            .filter(x -> x.serviceId.equals(serviceId))
            .orElseThrow(ApiException::notFound);
    if (!s.status.equals("PROPOSED"))
      throw new ApiException(HttpStatus.CONFLICT, "Only proposed objectives can be approved.");
    for (var old : slos.findByServiceIdAndStatus(serviceId, "ACTIVE")) {
      if (old.kind.equals(s.kind)) {
        old.status = "RETIRED";
        slos.save(old);
      }
    }
    slos.flush();
    s.status = "ACTIVE";
    s.approvedBy = user;
    s.approvedAt = Instant.now(clock);
    return slos.save(s);
  }
}
