package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "alerts")
public class Alert extends BaseEntity {
  public UUID serviceId;
  public UUID incidentId;
  public String conditionKey;
  public String severity;
  public String status = "OPEN";

  @Column(columnDefinition = "text")
  public String message;

  @Column(columnDefinition = "text")
  public String evidence;

  public Instant lastSeen;
  public UUID acknowledgedBy;
  public Instant acknowledgedAt;
  public Instant resolvedAt;
  public int healthyStreak;
}
