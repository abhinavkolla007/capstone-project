package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.service.EvaluationService;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class PostgresIntegrationTest {
  @Container static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:17-alpine");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", db::getJdbcUrl);
    r.add("spring.datasource.username", db::getUsername);
    r.add("spring.datasource.password", db::getPassword);
    r.add("spring.flyway.enabled", () -> true);
    r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
  }

  @Autowired CloudServiceRepository services;
  @Autowired TelemetryMetricRepository telemetry;
  @Autowired SloRepository slos;
  @Autowired EvaluationService evaluation;
  @Autowired AlertRepository alerts;
  @Autowired RecommendationRepository recommendations;

  @Test
  void migrationAndIngestionDeduplicationWorkOnPostgres() {
    var s = new CloudService();
    s.name = "Payment";
    s.metricName = "postgres-payment";
    s.source = "DEMO";
    services.save(s);
    var slo = new Slo();
    slo.serviceId = s.id;
    slo.kind = "AVAILABILITY";
    slo.target = 99.9;
    slo.status = "ACTIVE";
    slos.save(slo);
    Instant now = Instant.now();
    for (int n = 0; n < 3; n++) {
      var m = new TelemetryMetric();
      m.serviceId = s.id;
      m.source = "DEMO";
      m.quality = "VALID";
      m.coverage = 100;
      m.windowStart = now.plusSeconds(n * 60 - 60);
      m.windowEnd = now.plusSeconds(n * 60);
      m.requests = 1000.0;
      m.failures = 100.0;
      m.p95 = 900.0;
      m.databaseLatency = 640.0;
      evaluation.ingest(m);
      evaluation.ingest(m);
    }
    assertThat(
            telemetry.findByServiceIdAndSourceAndWindowEndAfterOrderByWindowEndAsc(
                s.id, "DEMO", now.minusSeconds(60)))
        .hasSize(3);
    assertThat(
            alerts.findByServiceIdOrderByCreatedAtDesc(s.id).stream()
                .filter(a -> a.conditionKey.equals("BURN")))
        .hasSize(1);
    var evidence = recommendations.findByServiceIdOrderByCreatedAtDesc(s.id);
    assertThat(evidence).hasSize(2);
    assertThat(evidence).allMatch(r -> r.possibleCause.equals("Database performance degradation"));
    assertThat(evidence.stream().map(r -> r.incidentId).distinct()).hasSize(1);
  }

  @Test
  void replayCannotAdvanceAlertRecovery() {
    var service = new CloudService();
    service.name = "Replay";
    service.metricName = "replay-service";
    service.source = "DEMO";
    services.save(service);
    Instant time = Instant.now();
    var missing = new TelemetryMetric();
    missing.serviceId = service.id;
    missing.source = "DEMO";
    missing.quality = "NO_DATA";
    missing.windowStart = time.minusSeconds(60);
    missing.windowEnd = time;
    evaluation.ingest(missing);
    var valid = new TelemetryMetric();
    valid.serviceId = service.id;
    valid.source = "DEMO";
    valid.quality = "VALID";
    valid.coverage = 100;
    valid.requests = 1000.0;
    valid.failures = 0.0;
    valid.windowStart = time;
    valid.windowEnd = time.plusSeconds(60);
    evaluation.ingest(valid);
    evaluation.ingest(valid);
    evaluation.ingest(valid);
    var alert = alerts.findByServiceIdOrderByCreatedAtDesc(service.id).getFirst();
    assertThat(alert.status).isEqualTo("OPEN");
    assertThat(alert.healthyStreak).isEqualTo(1);
  }
}
