package com.cloudreliability.platform.sli;

import com.cloudreliability.platform.entity.TelemetryMetric;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class LatencySLIService {
  private final ObjectMapper json = new ObjectMapper();

  public NavigableMap<Double, Double> aggregate(List<TelemetryMetric> data) {
    var buckets = new TreeMap<Double, Double>();
    for (var m : data) {
      if (!"VALID".equals(m.quality)) continue;
      try {
        var fields = json.readTree(m.buckets).fields();
        while (fields.hasNext()) {
          var e = fields.next();
          double boundary =
              e.getKey().equals("+Inf") ? Double.POSITIVE_INFINITY : Double.parseDouble(e.getKey());
          buckets.merge(boundary, e.getValue().asDouble(), Double::sum);
        }
      } catch (Exception e) {
        throw new IllegalArgumentException("Invalid histogram data", e);
      }
    }
    return buckets;
  }

  public Double good(List<TelemetryMetric> data, double threshold) {
    return aggregate(data).get(threshold);
  }

  public Double recommendThreshold(List<TelemetryMetric> data) {
    var b = aggregate(data);
    double total = b.getOrDefault(Double.POSITIVE_INFINITY, 0.0);
    if (total <= 0) return null;
    Double p95 =
        b.entrySet().stream()
            .filter(e -> Double.isFinite(e.getKey()) && e.getValue() / total >= .95)
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(null);
    if (p95 == null) return null;
    return b.keySet().stream()
        .filter(k -> Double.isFinite(k) && k >= p95 * 1.2)
        .findFirst()
        .orElse(p95);
  }
}
