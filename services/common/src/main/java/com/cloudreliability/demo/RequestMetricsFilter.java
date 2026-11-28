package com.cloudreliability.demo;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RequestMetricsFilter extends OncePerRequestFilter {
  private final LongCounter requests;
  private final DoubleHistogram latency;
  private final String service;

  public RequestMetricsFilter(Meter meter, @Value("${spring.application.name}") String service) {
    this.service = service;
    requests = meter.counterBuilder("demo_requests").build();
    latency =
        meter
            .histogramBuilder("demo_latency_ms")
            .setExplicitBucketBoundariesAdvice(
                List.of(25.0, 50.0, 100.0, 250.0, 500.0, 1000.0, 2000.0, 5000.0))
            .build();
    requests.add(0, attributes("success"));
    requests.add(0, attributes("error"));
  }

  private Attributes attributes(String outcome) {
    return Attributes.builder().put("service", service).put("outcome", outcome).build();
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith("/api/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    long start = System.nanoTime();
    boolean failed = false;
    try {
      chain.doFilter(req, res);
    } catch (ServletException | IOException | RuntimeException e) {
      failed = true;
      throw e;
    } finally {
      var attrs = attributes(failed || res.getStatus() >= 500 ? "error" : "success");
      requests.add(1, attrs);
      latency.record((System.nanoTime() - start) / 1_000_000.0, attrs);
    }
  }
}
