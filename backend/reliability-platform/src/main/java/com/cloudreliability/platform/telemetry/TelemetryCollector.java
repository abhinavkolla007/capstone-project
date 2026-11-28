package com.cloudreliability.platform.telemetry;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.service.EvaluationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.time.temporal.ChronoUnit;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class TelemetryCollector {
  private static final Logger log = LoggerFactory.getLogger(TelemetryCollector.class);
  private final CloudServiceRepository services;
  private final PrometheusService prom;
  private final EvaluationService evaluation;
  private final ObjectMapper json;
  private final boolean enabled;
  private final com.cloudreliability.platform.cloud.KubernetesHealthService kubernetes;

  public TelemetryCollector(
      CloudServiceRepository s,
      PrometheusService p,
      EvaluationService e,
      ObjectMapper j,
      @Value("${reliability.collect-enabled}") boolean enabled,
      com.cloudreliability.platform.cloud.KubernetesHealthService kubernetes) {
    services = s;
    prom = p;
    evaluation = e;
    json = j;
    this.enabled = enabled;
    this.kubernetes = kubernetes;
  }

  @Scheduled(fixedDelayString = "${reliability.poll-ms}", initialDelay = 15000)
  public void collect() {
    if (!enabled) return;
    Instant end = Instant.now().truncatedTo(ChronoUnit.MINUTES);
    for (var service : services.findAll()) {
      if (service.enabled && service.source.equals("PROMETHEUS")) collectService(service, end);
    }
  }

  private void collectService(CloudService service, Instant end) {
    var m = new TelemetryMetric();
    m.serviceId = service.id;
    m.source = "PROMETHEUS";
    m.windowStart = end.minusSeconds(60);
    m.windowEnd = end;
    m.quality = "NO_DATA";
    // Metric names are validated on registration, so they cannot inject PromQL.
    String label = "{service=\"" + service.metricName + "\"}";
    try {
      var health = kubernetes.read(service.metricName);
      if (health != null) {
        m.readyPods = health.readyPods();
        m.totalPods = health.totalPods();
        m.healthyContainers = health.readyContainers();
        m.totalContainers = health.totalContainers();
      }
      Double seen = prom.scalar("max(demo_last_seen" + label + ")", end);
      if (seen == null || end.getEpochSecond() - seen > 120) {
        evaluation.ingest(m);
        return;
      }
      m.requests = prom.scalar("sum(increase(demo_requests" + label + "[60s]))", end);
      m.failures =
          prom.scalar(
              "sum(increase(demo_requests{service=\""
                  + service.metricName
                  + "\",outcome=\"error\"}[60s]))",
              end);
      if (m.requests == null) {
        evaluation.ingest(m);
        return;
      }
      m.failures = m.failures == null ? 0 : Math.min(m.failures, m.requests);
      var buckets = prom.buckets(label, end);
      m.buckets = json.writeValueAsString(buckets);
      m.p50 =
          prom.scalar(
              "histogram_quantile(0.5, sum by(le)(rate(demo_latency_ms_bucket" + label + "[60s])))",
              end);
      m.p95 =
          prom.scalar(
              "histogram_quantile(0.95, sum by(le)(rate(demo_latency_ms_bucket"
                  + label
                  + "[60s])))",
              end);
      m.p99 =
          prom.scalar(
              "histogram_quantile(0.99, sum by(le)(rate(demo_latency_ms_bucket"
                  + label
                  + "[60s])))",
              end);
      m.cpu = prom.scalar("avg(demo_cpu" + label + ")", end);
      m.memory = prom.scalar("avg(demo_memory" + label + ")", end);
      m.disk = prom.scalar("avg(demo_disk" + label + ")", end);
      m.databaseLatency = prom.scalar("avg(demo_database_latency" + label + ")", end);
      m.network = prom.scalar("sum(demo_network_bytes_per_second" + label + ")", end);
      m.uptime = prom.scalar("min(demo_uptime" + label + ")", end);
      if (health == null) {
        Double containers = prom.scalar("count(demo_last_seen" + label + ")", end);
        m.totalContainers = containers == null ? null : containers.intValue();
        Double healthy = prom.scalar("count((time() - demo_last_seen" + label + ") < 120)", end);
        m.healthyContainers = healthy == null ? 0 : healthy.intValue();
      }
      Double scrapes = prom.scalar("min(count_over_time(demo_last_seen" + label + "[60s]))", end);
      m.coverage = scrapes == null ? 0 : Math.min(100, scrapes / 4 * 100);
      m.quality = m.coverage >= 75 ? "VALID" : "PARTIAL";
    } catch (Exception e) {
      m.quality = "NO_DATA";
      m.coverage = 0;
      log.warn("Collection failed for {}: {}", service.metricName, e.getClass().getSimpleName());
    }
    try {
      evaluation.ingest(m);
    } catch (Exception e) {
      log.error("Could not persist service telemetry {}", service.metricName, e);
    }
  }
}
