package com.cloudreliability.platform.entity;

import jakarta.persistence.*;
import java.util.UUID;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "cloud_resources")
public class CloudResource extends BaseEntity {
  public UUID serviceId;
  public String provider;
  public String resourceType;
  public String externalId;
  public String region;
}
