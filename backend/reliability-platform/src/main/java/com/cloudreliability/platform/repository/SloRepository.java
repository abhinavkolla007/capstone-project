package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.Slo;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SloRepository extends JpaRepository<Slo, UUID> {
  java.util.List<Slo> findByServiceIdOrderByCreatedAtDesc(UUID serviceId);

  java.util.List<Slo> findByServiceIdAndStatus(UUID serviceId, String status);
}
