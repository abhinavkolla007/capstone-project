package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "slo_policies")
public class SloPolicy extends BaseEntity {
  @Column(unique = true)
  public UUID serviceId;

  public int historyDays = 30;
  public double safetyMargin = 0.05;
  public double warningBurn = 2;
  public double criticalBurn = 6;
  public int minRequests = 100;
  public double minCoverage = 80;
  public int recoveryStreak = 3;
}
