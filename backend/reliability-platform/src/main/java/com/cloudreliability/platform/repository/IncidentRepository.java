package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.Incident;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
  java.util.List<Incident> findByServiceIdOrderByCreatedAtDesc(UUID serviceId);
}
