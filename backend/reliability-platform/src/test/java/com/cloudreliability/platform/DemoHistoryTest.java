package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.service.*;
import com.cloudreliability.platform.slo.SLOGenerationService;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DemoHistoryTest {
  @Test
  void freshReviewHistoryIsContiguousAndSupportsEveryTrainingPeriod() {
    var services = mock(CloudServiceRepository.class);
    var telemetry = mock(TelemetryMetricRepository.class);
    var evaluations = mock(EvaluationService.class);
    var generation = mock(SLOGenerationService.class);
    var samples = new ArrayList<TelemetryMetric>();
    when(services.findAll()).thenReturn(List.of());
    when(telemetry.save(any())).thenAnswer(call -> { samples.add(call.getArgument(0)); return call.getArgument(0); });
    doAnswer(call -> { samples.add(call.getArgument(0)); return null; }).when(evaluations).ingest(any());
    when(generation.generate(any(), eq(30))).thenReturn(new Slo());
    new DemoDataService(services, telemetry, evaluations, generation, true).seed(UUID.randomUUID());
    var id = samples.getFirst().serviceId;
    var history = samples.stream().filter(m -> m.serviceId.equals(id)).sorted(Comparator.comparing(m -> m.windowEnd)).toList();
    for (int i = 1; i < history.size(); i++) assertThat(history.get(i).windowStart).isEqualTo(history.get(i - 1).windowEnd);
    Instant end = history.getLast().windowEnd.plusSeconds(30);
    for (int days : List.of(7, 15, 30)) {
      Instant start = end.minus(Duration.ofDays(days));
      double seconds = history.stream().filter(m -> !m.windowStart.isBefore(start)).mapToLong(m -> Duration.between(m.windowStart, m.windowEnd).toSeconds()).sum();
      assertThat(seconds / (days * 86400.0)).isGreaterThan(.8);
    }
  }
}
