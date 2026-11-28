package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "incidents")
public class Incident extends BaseEntity {
  public UUID serviceId;
  public String title;
  public String status = "OPEN";
  public Instant resolvedAt;
}
