package com.cloudreliability.platform.entity;

import jakarta.persistence.*;

/** Persistence model. Business decisions live in services. */
@Entity
@Table(name = "users")
public class UserAccount extends BaseEntity {
  @Column(unique = true, nullable = false)
  public String email;

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Column(nullable = false)
  public String passwordHash;

  @Column(nullable = false)
  public String role = "DEVELOPER";

  public boolean enabled = true;
}
