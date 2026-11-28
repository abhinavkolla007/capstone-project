package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "reliability_evaluations")
public class ReliabilityEvaluation extends BaseEntity {
  public UUID serviceId;
  public UUID sloId;
  public Instant windowStart;
  public Instant windowEnd;
  public String quality;
  public Double availability;
  public Double errorRate;
  public Double latencySuccess;
  public Double allowed;
  public Double consumed;
  public Double remaining;
  public Double remainingPercent;
  public Double burnRate;
  public int burnWindowMinutes = 5;
  public String health;
}
