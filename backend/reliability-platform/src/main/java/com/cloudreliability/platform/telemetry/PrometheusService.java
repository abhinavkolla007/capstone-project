package com.cloudreliability.platform.telemetry;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PrometheusService {
  private final String url;
  private final ObjectMapper json;
  private final HttpClient client =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

  public PrometheusService(@Value("${reliability.prometheus-url}") String url, ObjectMapper json) {
    this.url = url;
    this.json = json;
  }

  public JsonNode query(String expression, Instant at) throws Exception {
    var uri =
        URI.create(
            url
                + "/api/v1/query?query="
                + URLEncoder.encode(expression, java.nio.charset.StandardCharsets.UTF_8)
                + "&time="
                + at.getEpochSecond());
    var response =
        client.send(
            HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 200)
      throw new IllegalStateException("Prometheus HTTP " + response.statusCode());
    var body = json.readTree(response.body());
    if (!"success".equals(body.path("status").asText()))
      throw new IllegalStateException("Prometheus query failed");
    return body.path("data").path("result");
  }

  public Double scalar(String expression, Instant at) throws Exception {
    var values = query(expression, at);
    if (values.isEmpty()) return null;
    double v = Double.parseDouble(values.get(0).path("value").get(1).asText());
    return Double.isFinite(v) ? v : null;
  }

  public Map<String, Double> buckets(String label, Instant at) throws Exception {
    Map<String, Double> result = new TreeMap<>();
    for (var item : query("sum by (le) (increase(demo_latency_ms_bucket" + label + "[60s]))", at)) {
      double v = Double.parseDouble(item.path("value").get(1).asText());
      if (Double.isFinite(v)) result.put(item.path("metric").path("le").asText(), v);
    }
    return result;
  }
}
