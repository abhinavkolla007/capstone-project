package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.TelemetryMetric;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelemetryMetricRepository extends JpaRepository<TelemetryMetric, UUID> {
  java.util.List<TelemetryMetric> findByServiceIdAndSourceAndWindowEndAfterOrderByWindowEndAsc(
      UUID serviceId, String source, java.time.Instant since);

  java.util.Optional<TelemetryMetric> findFirstByServiceIdAndSourceOrderByWindowEndDesc(
      UUID serviceId, String source);

  boolean existsByServiceIdAndSourceAndWindowEnd(
      UUID serviceId, String source, java.time.Instant end);

  long deleteByWindowEndBefore(java.time.Instant cutoff);
}
