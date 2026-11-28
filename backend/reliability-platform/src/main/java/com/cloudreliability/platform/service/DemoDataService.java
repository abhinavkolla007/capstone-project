package com.cloudreliability.platform.service;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.slo.SLOGenerationService;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemoDataService {
  private final CloudServiceRepository services;
  private final TelemetryMetricRepository telemetry;
  private final EvaluationService evaluations;
  private final SLOGenerationService generation;
  private final boolean enabled;

  private record Fault(String mode, Instant expires) {}

  private final Map<UUID, Fault> faults = new ConcurrentHashMap<>();

  public DemoDataService(
      CloudServiceRepository s,
      TelemetryMetricRepository t,
      EvaluationService e,
      SLOGenerationService g,
      @Value("${reliability.demo-enabled}") boolean enabled) {
    services = s;
    telemetry = t;
    evaluations = e;
    generation = g;
    this.enabled = enabled;
  }

  @Transactional
  public void seed(UUID admin) {
    if (!enabled) return;
    Instant end = Instant.now().truncatedTo(ChronoUnit.MINUTES);
    for (String name : List.of("user", "order", "payment")) {
      if (services.findAll().stream().anyMatch(s -> s.metricName.equals("review-" + name)))
        continue;
      var s = new CloudService();
      s.name = Character.toUpperCase(name.charAt(0)) + name.substring(1) + " Service · Review";
      s.metricName = "review-" + name;
      s.source = "DEMO";
      s.description = "Synthetic review dataset. Not live production telemetry.";
      services.save(s);
      // Daily history joins the minute samples without a 23-hour coverage gap.
      Instant dailyEnd = end.minusSeconds(3600);
      for (int day = 30; day >= 1; day--) {
        var m = sample(s, dailyEnd.minus(Duration.ofDays(day - 1)), "normal");
        m.windowStart = dailyEnd.minus(Duration.ofDays(day));
        m.requests = 100000.0;
        m.failures = 40.0;
        m.buckets = "{\"100\":50000,\"250\":96000,\"500\":99000,\"1000\":99500,\"+Inf\":100000}";
        telemetry.save(m);
      }
      for (int minute = 59; minute >= 6; minute--)
        telemetry.save(sample(s, end.minusSeconds(minute * 60L), "normal"));
      telemetry.flush();
      var objective = generation.generate(s, 30);
      generation.approve(s.id, objective.id, admin);
      for (int minute = 5; minute >= 0; minute--)
        evaluations.ingest(
            sample(
                s, end.minusSeconds(minute * 60L), name.equals("payment") ? "database" : "normal"));
      if (name.equals("payment"))
        faults.put(s.id, new Fault("database", Instant.now().plusSeconds(600)));
    }
  }

  public void setFault(UUID id, String mode) {
    if (!enabled) throw new ApiException(HttpStatus.NOT_FOUND, "Demo controls are disabled.");
    if (!List.of("normal", "errors", "latency", "database", "cpu", "memory").contains(mode))
      throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown demo fault.");
    faults.put(id, new Fault(mode, Instant.now().plusSeconds(300)));
  }

  @Scheduled(fixedDelay = 60000, initialDelay = 60000)
  public void tick() {
    if (!enabled) return;
    Instant end = Instant.now().truncatedTo(ChronoUnit.MINUTES);
    for (var s : services.findAll()) {
      if (s.enabled && s.source.equals("DEMO")) {
        var f = faults.get(s.id);
        String mode = f != null && f.expires.isAfter(Instant.now()) ? f.mode : "normal";
        evaluations.ingest(sample(s, end, mode));
      }
    }
  }

  public TelemetryMetric sample(CloudService s, Instant end, String mode) {
    var m = new TelemetryMetric();
    m.serviceId = s.id;
    m.source = "DEMO";
    m.windowStart = end.minusSeconds(60);
    m.windowEnd = end;
    m.quality = "VALID";
    m.coverage = 100;
    double wave = Math.sin(end.getEpochSecond() / 300.0);
    m.requests = 1500 + wave * 100;
    m.failures =
        m.requests * (mode.equals("errors") ? 0.04 : mode.equals("database") ? 0.012 : 0.0004);
    m.p50 = 85 + wave * 10;
    m.p95 = 220 + wave * 30;
    m.p99 = 340 + wave * 40;
    m.cpu = 34 + wave * 8;
    m.memory = 49 + wave * 3;
    m.databaseLatency = 25.0;
    m.disk = 31.0;
    m.network = 125000.0;
    m.uptime = 86400.0;
    m.healthyContainers = 1;
    m.totalContainers = 1;
    if (mode.equals("database")) {
      m.databaseLatency = 640.0;
      m.p95 = 920.0;
      m.p99 = 1280.0;
    }
    if (mode.equals("latency")) {
      m.p95 = 1100.0;
      m.p99 = 1600.0;
    }
    if (mode.equals("cpu")) {
      m.cpu = 96.0;
      m.p95 = 850.0;
    }
    if (mode.equals("memory")) {
      m.memory = 94.0;
      m.p95 = 900.0;
    }
    m.buckets =
        "{\"100\":"
            + (m.requests * 0.5)
            + ",\"250\":"
            + (m.requests * (m.p95 < 250 ? 0.96 : 0.65))
            + ",\"500\":"
            + (m.requests * (m.p95 < 500 ? 0.99 : 0.8))
            + ",\"1000\":"
            + (m.requests * 0.995)
            + ",\"+Inf\":"
            + m.requests
            + "}";
    return m;
  }
}
