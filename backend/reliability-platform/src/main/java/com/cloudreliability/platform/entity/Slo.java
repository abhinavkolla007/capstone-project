package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "slos")
public class Slo extends BaseEntity {
  public UUID serviceId;
  public String kind;
  public double target;
  public Double latencyThreshold;
  public int windowDays = 30;
  public String status = "PROPOSED";
  public String trainingSource;
  public Instant trainingStart;
  public Instant trainingEnd;
  public int sampleCount;
  public String algorithm = "weighted-margin-v1";

  @Column(columnDefinition = "text")
  public String explanation;

  public UUID approvedBy;
  public Instant approvedAt;
}
