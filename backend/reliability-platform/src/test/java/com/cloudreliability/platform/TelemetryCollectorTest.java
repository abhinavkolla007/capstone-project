package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.cloudreliability.platform.cloud.KubernetesHealthService;
import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.CloudServiceRepository;
import com.cloudreliability.platform.service.EvaluationService;
import com.cloudreliability.platform.telemetry.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TelemetryCollectorTest {
  @Test
  void kubernetesContainerReadinessIsNotOverwrittenByExporterCounts() throws Exception {
    var services = mock(CloudServiceRepository.class);
    var prom = mock(PrometheusService.class);
    var evaluations = mock(EvaluationService.class);
    var kubernetes = mock(KubernetesHealthService.class);
    var service = new CloudService();
    service.metricName = "payment-service";
    when(services.findAll()).thenReturn(List.of(service));
    when(prom.scalar(anyString(), any())).thenReturn(100.0);
    when(prom.scalar(startsWith("max(demo_last_seen"), any())).thenReturn((double) Instant.now().getEpochSecond());
    when(prom.buckets(anyString(), any())).thenReturn(Map.of("+Inf", 100.0));
    when(kubernetes.read(service.metricName)).thenReturn(new KubernetesHealthService.Health(1, 2, 2, 3));
    new TelemetryCollector(services, prom, evaluations, new ObjectMapper(), true, kubernetes).collect();
    var sample = ArgumentCaptor.forClass(TelemetryMetric.class);
    verify(evaluations).ingest(sample.capture());
    assertThat(sample.getValue().quality).isEqualTo("VALID");
    assertThat(sample.getValue().totalContainers).isEqualTo(3);
    assertThat(sample.getValue().healthyContainers).isEqualTo(2);
    assertThat(sample.getValue().readyPods).isEqualTo(1);
  }
}
