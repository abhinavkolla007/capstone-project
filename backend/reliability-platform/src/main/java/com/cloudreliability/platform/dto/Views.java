package com.cloudreliability.platform.dto;

import com.cloudreliability.platform.entity.*;
import java.time.Instant;
import java.util.*;

/** Explicit API projections keep persistence and credential fields out of responses. */
public class Views {
  public record Metric(
      UUID id,
      Instant time,
      String source,
      String quality,
      double coverage,
      Double requests,
      Double failures,
      Double p50,
      Double p95,
      Double p99,
      Double cpu,
      Double memory,
      Double disk,
      Double network,
      Double databaseLatency,
      Double uptime,
      Integer healthyContainers,
      Integer totalContainers,
      Integer readyPods,
      Integer totalPods) {}

  public static Metric metric(TelemetryMetric m) {
    return m == null
        ? null
        : new Metric(
            m.id,
            m.windowEnd,
            m.source,
            m.quality,
            m.coverage,
            m.requests,
            m.failures,
            m.p50,
            m.p95,
            m.p99,
            m.cpu,
            m.memory,
            m.disk,
            m.network,
            m.databaseLatency,
            m.uptime,
            m.healthyContainers,
            m.totalContainers,
            m.readyPods,
            m.totalPods);
  }

  public record Objective(
      UUID id,
      String kind,
      double target,
      Double latencyThreshold,
      int windowDays,
      String status,
      String trainingSource,
      int sampleCount,
      String explanation,
      Instant createdAt) {}

  public static Objective slo(Slo s) {
    return s == null
        ? null
        : new Objective(
            s.id,
            s.kind,
            s.target,
            s.latencyThreshold,
            s.windowDays,
            s.status,
            s.trainingSource,
            s.sampleCount,
            s.explanation,
            s.createdAt);
  }

  public record Evaluation(
      UUID sloId,
      String health,
      String quality,
      Instant time,
      Double availability,
      Double errorRate,
      Double allowed,
      Double consumed,
      Double remaining,
      Double remainingPercent,
      Double burnRate,
      int burnWindowMinutes,
      Double latencySuccess) {}

  public static Evaluation evaluation(ReliabilityEvaluation e) {
    return e == null
        ? null
        : new Evaluation(
            e.sloId,
            e.health,
            e.quality,
            e.windowEnd,
            e.availability,
            e.errorRate,
            e.allowed,
            e.consumed,
            e.remaining,
            e.remainingPercent,
            e.burnRate,
            e.burnWindowMinutes,
            e.latencySuccess);
  }

  public record ServiceView(
      UUID id,
      String name,
      String metricName,
      String environment,
      String description,
      String source,
      boolean enabled,
      boolean stale,
      Metric telemetry,
      Evaluation evaluation,
      Objective slo) {}

  public record AlertView(
      UUID id,
      UUID serviceId,
      UUID incidentId,
      String condition,
      String severity,
      String status,
      String message,
      String evidence,
      Instant createdAt,
      Instant lastSeen,
      Instant acknowledgedAt,
      Instant resolvedAt) {}

  public static AlertView alert(Alert a) {
    return new AlertView(
        a.id,
        a.serviceId,
        a.incidentId,
        a.conditionKey,
        a.severity,
        a.status,
        a.message,
        a.evidence,
        a.createdAt,
        a.lastSeen,
        a.acknowledgedAt,
        a.resolvedAt);
  }

  public record IncidentView(
      UUID id,
      UUID serviceId,
      String title,
      String status,
      Instant startedAt,
      Instant resolvedAt) {}

  public static IncidentView incident(Incident i) {
    return new IncidentView(i.id, i.serviceId, i.title, i.status, i.createdAt, i.resolvedAt);
  }

  public record Advice(
      UUID id,
      UUID serviceId,
      UUID incidentId,
      String possibleCause,
      String evidence,
      String action,
      String confidence,
      String status) {}

  public static Advice advice(Recommendation r) {
    return new Advice(
        r.id,
        r.serviceId,
        r.incidentId,
        r.possibleCause,
        r.evidence,
        r.action,
        r.confidence,
        r.status);
  }

  public record Policy(
      int historyDays,
      double safetyMargin,
      double warningBurn,
      double criticalBurn,
      int minRequests,
      double minCoverage,
      int recoveryStreak) {}

  public static Policy policy(SloPolicy p) {
    return new Policy(
        p.historyDays,
        p.safetyMargin,
        p.warningBurn,
        p.criticalBurn,
        p.minRequests,
        p.minCoverage,
        p.recoveryStreak);
  }
}
