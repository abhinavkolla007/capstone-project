package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "cloud_services")
public class CloudService extends BaseEntity {
  @Column(nullable = false)
  public String name;

  @Column(nullable = false, unique = true)
  public String metricName;

  public String environment = "local";
  public String description;
  public String source = "PROMETHEUS";
  public boolean enabled = true;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "service_assignments", joinColumns = @JoinColumn(name = "service_id"))
  @Column(name = "user_id")
  public java.util.Set<UUID> assignedUsers = new java.util.HashSet<>();
}
