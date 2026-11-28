package com.cloudreliability.platform.service;

import com.cloudreliability.platform.repository.*;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionService {
  private final TelemetryMetricRepository telemetry;
  private final ReliabilityEvaluationRepository evaluations;

  public RetentionService(
      TelemetryMetricRepository telemetry, ReliabilityEvaluationRepository evaluations) {
    this.telemetry = telemetry;
    this.evaluations = evaluations;
  }

  /** Retain enough detailed history for 30-day training; incident audit records stay intact. */
  @Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
  @Transactional
  public void clean() {
    Instant cutoff = Instant.now().minusSeconds(35L * 86400);
    telemetry.deleteByWindowEndBefore(cutoff);
    evaluations.deleteByCreatedAtBefore(cutoff);
  }
}
