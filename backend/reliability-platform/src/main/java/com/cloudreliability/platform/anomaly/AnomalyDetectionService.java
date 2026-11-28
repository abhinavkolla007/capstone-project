package com.cloudreliability.platform.anomaly;

import com.cloudreliability.platform.entity.TelemetryMetric;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class AnomalyDetectionService {
  public record Anomaly(
      boolean detected, Double zScore, Double deviationPercent, String explanation) {}

  public Anomaly detect(List<TelemetryMetric> baseline, TelemetryMetric current) {
    var values =
        baseline.stream()
            .filter(
                m ->
                    m.windowEnd.isBefore(current.windowEnd)
                        && m.p95 != null
                        && "VALID".equals(m.quality))
            .map(m -> m.p95)
            .toList();
    if (values.size() < 5 || current.p95 == null)
      return new Anomaly(false, null, null, "Insufficient preceding latency samples.");
    double mean = values.stream().mapToDouble(v -> v).average().orElse(0),
        variance = values.stream().mapToDouble(v -> Math.pow(v - mean, 2)).average().orElse(0);
    double z = (current.p95 - mean) / Math.max(Math.sqrt(variance), 10),
        deviation = mean > 0 ? 100 * (current.p95 - mean) / mean : 0;
    boolean anomaly = z > 3 && deviation > 50 && current.p95 - mean > 100;
    return new Anomaly(
        anomaly,
        z,
        deviation,
        anomaly
            ? String.format(
                Locale.ROOT, "P95 is %.0f%% above the preceding baseline (z=%.1f).", deviation, z)
            : "Latency is within the baseline tolerance.");
  }
}
