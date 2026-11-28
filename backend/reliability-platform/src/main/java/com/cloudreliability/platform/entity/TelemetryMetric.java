package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "telemetry_metrics")
public class TelemetryMetric extends BaseEntity {
  @Column(nullable = false)
  public UUID serviceId;

  @Column(nullable = false)
  public Instant windowStart;

  @Column(nullable = false)
  public Instant windowEnd;

  public String source;
  public String quality;
  public double coverage;
  public Double requests;
  public Double failures;
  public Double p50;
  public Double p95;
  public Double p99;
  public Double cpu;
  public Double memory;
  public Double disk;
  public Double network;
  public Double databaseLatency;
  public Double uptime;
  public Integer healthyContainers;
  public Integer totalContainers;
  public Integer readyPods;
  public Integer totalPods;

  @Column(columnDefinition = "text")
  public String buckets = "{}";
}
