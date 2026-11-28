package com.cloudreliability.platform.recommendation;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.RecommendationRepository;
import org.springframework.stereotype.Service;

@Service
public class RecommendationService {
  private final RecommendationRepository repository;

  public RecommendationService(RecommendationRepository repository) {
    this.repository = repository;
  }

  public void recommend(TelemetryMetric m, Incident incident) {
    var r = new Recommendation();
    r.serviceId = m.serviceId;
    r.incidentId = incident.id;
    if (m.databaseLatency != null && m.databaseLatency > 300) {
      r.possibleCause = "Database performance degradation";
      r.action = "Inspect slow queries, indexes, pool saturation and dependency traces.";
    } else if (m.cpu != null && m.cpu > 85) {
      r.possibleCause = "CPU saturation";
      r.action =
          "Inspect hot paths and load. Consider increasing replicas after checking downstream"
              + " capacity.";
    } else if (m.memory != null && m.memory > 85) {
      r.possibleCause = "Memory pressure";
      r.action = "Inspect heap growth and GC pauses; review container limits if pressure persists.";
    } else {
      r.possibleCause = "Application or dependency errors";
      r.action = "Review recent deployments, failed-request logs and dependency health.";
    }
    r.confidence = "MEDIUM";
    r.evidence =
        "At "
            + m.windowEnd
            + ": P95="
            + m.p95
            + " ms, CPU="
            + m.cpu
            + "%, memory="
            + m.memory
            + "%, DB="
            + m.databaseLatency
            + " ms. These concurrent signals suggest investigation; they do not prove causation.";
    repository.save(r);
  }
}
