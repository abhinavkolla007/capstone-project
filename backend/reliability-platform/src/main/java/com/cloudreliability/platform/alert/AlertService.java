package com.cloudreliability.platform.alert;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.recommendation.RecommendationService;
import com.cloudreliability.platform.repository.*;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class AlertService {
  private final AlertRepository alerts;
  private final IncidentRepository incidents;
  private final RecommendationService recommendations;

  public AlertService(AlertRepository a, IncidentRepository i, RecommendationService r) {
    alerts = a;
    incidents = i;
    recommendations = r;
  }

  /** Called under a service-row lock so simultaneous evaluations cannot duplicate active alerts. */
  public void evaluate(
      CloudService service,
      TelemetryMetric metric,
      String key,
      boolean violated,
      String severity,
      String message,
      int recovery) {
    var existing =
        alerts.findByServiceIdOrderByCreatedAtDesc(service.id).stream()
            .filter(a -> a.conditionKey.equals(key) && !a.status.equals("RESOLVED"))
            .findFirst();
    if (violated) {
      Alert a =
          existing.orElseGet(
              () -> {
                var incident =
                    incidents.findByServiceIdOrderByCreatedAtDesc(service.id).stream()
                        .filter(i -> !i.status.equals("RESOLVED"))
                        .findFirst()
                        .orElseGet(
                            () -> {
                              var i = new Incident();
                              i.serviceId = service.id;
                              i.title = service.name + " reliability degradation";
                              incidents.save(i);
                              return i;
                            });
                recommendations.recommend(metric, incident);
                var fresh = new Alert();
                fresh.serviceId = service.id;
                fresh.incidentId = incident.id;
                fresh.conditionKey = key;
                return fresh;
              });
      a.severity = severity;
      a.message = message;
      a.evidence = "Window ending " + metric.windowEnd + "; source=" + metric.source;
      a.lastSeen = Instant.now();
      a.healthyStreak = 0;
      alerts.save(a);
    } else
      existing.ifPresent(
          a -> {
            a.healthyStreak++;
            if (a.healthyStreak >= recovery) {
              a.status = "RESOLVED";
              a.resolvedAt = Instant.now();
            }
            alerts.save(a);
          });
  }

  public void resolveRecoveredIncidents(CloudService service) {
    var active =
        alerts.findByServiceIdOrderByCreatedAtDesc(service.id).stream()
            .filter(a -> !a.status.equals("RESOLVED"))
            .toList();
    for (var i : incidents.findByServiceIdOrderByCreatedAtDesc(service.id)) {
      if (!i.status.equals("RESOLVED")
          && active.stream().noneMatch(a -> i.id.equals(a.incidentId))) {
        i.status = "RESOLVED";
        i.resolvedAt = Instant.now();
        incidents.save(i);
      }
    }
  }
}
