package com.cloudreliability.platform.service;

import com.cloudreliability.platform.dto.Views;
import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.security.AccessService;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class PlatformQueryService {
  private final AccessService access;
  private final TelemetryMetricRepository telemetry;
  private final ReliabilityEvaluationRepository evaluations;
  private final SloRepository slos;

  public PlatformQueryService(
      AccessService a,
      TelemetryMetricRepository t,
      ReliabilityEvaluationRepository e,
      SloRepository s) {
    access = a;
    telemetry = t;
    evaluations = e;
    slos = s;
  }

  public Views.ServiceView view(CloudService s) {
    var m =
        telemetry.findFirstByServiceIdAndSourceOrderByWindowEndDesc(s.id, s.source).orElse(null);
    var e = evaluations.findFirstByServiceIdOrderByCreatedAtDesc(s.id).orElse(null);
    var target =
        slos.findByServiceIdAndStatus(s.id, "ACTIVE").stream()
            .filter(o -> o.kind.equals("AVAILABILITY"))
            .findFirst()
            .orElse(null);
    boolean stale = m == null || m.windowEnd.isBefore(Instant.now().minusSeconds(180));
    return new Views.ServiceView(
        s.id,
        s.name,
        s.metricName,
        s.environment,
        s.description,
        s.source,
        s.enabled,
        stale,
        Views.metric(m),
        Views.evaluation(e),
        Views.slo(target));
  }

  public List<Views.ServiceView> services() {
    return access.services().stream().map(this::view).toList();
  }

  public Map<String, Object> summary() {
    var list = services();
    double requests = 0, failures = 0;
    int healthy = 0, warning = 0, critical = 0, unknown = 0;
    for (var s : list) {
      if (s.stale() || s.evaluation() == null || s.evaluation().health().equals("NO_DATA")) {
        unknown++;
        continue;
      }
      switch (s.evaluation().health()) {
        case "CRITICAL" -> critical++;
        case "WARNING" -> warning++;
        default -> healthy++;
      }
      if (s.telemetry().requests() != null) {
        requests += s.telemetry().requests();
        failures += s.telemetry().failures();
      }
    }
    var result = new LinkedHashMap<String, Object>();
    result.put("total", list.size());
    result.put("healthy", healthy);
    result.put("warning", warning);
    result.put("critical", critical);
    result.put("unknown", unknown);
    result.put("availability", requests > 0 ? 100 * (requests - failures) / requests : null);
    return result;
  }
}
