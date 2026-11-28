package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "recommendations")
public class Recommendation extends BaseEntity {
  public UUID serviceId;
  public UUID incidentId;
  public String possibleCause;

  @Column(columnDefinition = "text")
  public String evidence;

  @Column(columnDefinition = "text")
  public String action;

  public String confidence;
  public String status = "NEW";
  public UUID reviewedBy;
  public Instant reviewedAt;
}
