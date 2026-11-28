package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.ReliabilityEvaluation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReliabilityEvaluationRepository
    extends JpaRepository<ReliabilityEvaluation, UUID> {
  java.util.Optional<ReliabilityEvaluation> findFirstByServiceIdOrderByCreatedAtDesc(
      UUID serviceId);

  java.util.List<ReliabilityEvaluation> findTop20ByServiceIdOrderByCreatedAtDesc(UUID serviceId);

  long deleteByCreatedAtBefore(java.time.Instant cutoff);
}
