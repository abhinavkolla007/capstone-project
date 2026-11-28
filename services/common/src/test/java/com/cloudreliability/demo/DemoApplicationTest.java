package com.cloudreliability.demo;

import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class DemoApplicationTest {
  static {
    System.setProperty("otel.metrics.exporter", "none");
    System.setProperty("otel.traces.exporter", "none");
    System.setProperty("otel.logs.exporter", "none");
  }

  @Test
  void applicationStartsWithInstrumentation() {}
}
