package com.cloudreliability.demo;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.*;
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk;
import java.io.File;
import java.lang.management.ManagementFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class TelemetryConfiguration {
  @Bean(destroyMethod = "close")
  io.opentelemetry.sdk.OpenTelemetrySdk otel() {
    return AutoConfiguredOpenTelemetrySdk.initialize().getOpenTelemetrySdk();
  }

  @Bean
  Meter meter(
      io.opentelemetry.sdk.OpenTelemetrySdk sdk,
      @Value("${spring.application.name}") String service,
      FaultService fault) {
    var meter = sdk.getMeter("cloud-reliability-demo");
    var attrs = Attributes.builder().put("service", service).build();
    meter
        .gaugeBuilder("demo_cpu")
        .buildWithCallback(
            m -> {
              var os =
                  (com.sun.management.OperatingSystemMXBean)
                      ManagementFactory.getOperatingSystemMXBean();
              m.record(Math.max(0, os.getProcessCpuLoad() * 100), attrs);
            });
    meter
        .gaugeBuilder("demo_memory")
        .buildWithCallback(
            m -> {
              var r = Runtime.getRuntime();
              m.record((r.totalMemory() - r.freeMemory()) * 100.0 / r.maxMemory(), attrs);
            });
    meter
        .gaugeBuilder("demo_disk")
        .buildWithCallback(
            m -> {
              var f = new File("/");
              m.record(100.0 * (f.getTotalSpace() - f.getUsableSpace()) / f.getTotalSpace(), attrs);
            });
    meter
        .gaugeBuilder("demo_uptime")
        .buildWithCallback(
            m -> m.record(ManagementFactory.getRuntimeMXBean().getUptime() / 1000.0, attrs));
    meter
        .gaugeBuilder("demo_database_latency")
        .buildWithCallback(m -> m.record(fault.databaseLatency, attrs));
    meter
        .gaugeBuilder("demo_last_seen")
        .buildWithCallback(m -> m.record(java.time.Instant.now().getEpochSecond(), attrs));
    var lastBytes = new java.util.concurrent.atomic.AtomicLong(-1);
    var lastTime = new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
    meter
        .gaugeBuilder("demo_network_bytes_per_second")
        .buildWithCallback(
            m -> {
              try {
                long total = 0;
                for (String line :
                    java.nio.file.Files.readAllLines(java.nio.file.Path.of("/proc/net/dev"))) {
                  if (!line.contains(":")) continue;
                  String[] values = line.substring(line.indexOf(':') + 1).trim().split("\\s+");
                  total += Long.parseLong(values[0]) + Long.parseLong(values[8]);
                }
                long now = System.nanoTime(),
                    previous = lastBytes.getAndSet(total),
                    before = lastTime.getAndSet(now);
                if (previous >= 0 && total >= previous)
                  m.record((total - previous) * 1_000_000_000.0 / (now - before), attrs);
              } catch (Exception ignored) {
                /* Not available outside Linux; no invented zero. */
              }
            });
    return meter;
  }
}
