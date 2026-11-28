package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.Alert;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, UUID> {
  java.util.List<Alert> findByServiceIdOrderByCreatedAtDesc(UUID serviceId);
}
