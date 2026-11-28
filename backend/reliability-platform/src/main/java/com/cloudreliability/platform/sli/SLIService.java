package com.cloudreliability.platform.sli;

import com.cloudreliability.platform.entity.TelemetryMetric;
import java.util.*;
import org.springframework.stereotype.Service;

/** Pure event-based calculations. Null means no evidence, never automatic success. */
@Service
public class SLIService {
  public record Indicators(
      double requests, double failures, Double availability, Double errorRate) {}

  public Indicators calculate(List<TelemetryMetric> samples) {
    double n = 0, f = 0;
    for (var m : samples) {
      if (m.requests != null && m.failures != null && "VALID".equals(m.quality)) {
        n += m.requests;
        f += m.failures;
      }
    }
    return new Indicators(n, f, n > 0 ? 100 * (n - f) / n : null, n > 0 ? 100 * f / n : null);
  }

  public double percentile(List<Double> values, double quantile) {
    if (values.isEmpty() || quantile <= 0 || quantile > 1)
      throw new IllegalArgumentException("Nonempty samples and quantile in (0,1] required");
    var sorted = values.stream().sorted().toList();
    return sorted.get((int) Math.ceil(quantile * sorted.size()) - 1);
  }
}
