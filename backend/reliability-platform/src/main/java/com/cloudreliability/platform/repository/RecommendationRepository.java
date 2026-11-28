package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.Recommendation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationRepository extends JpaRepository<Recommendation, UUID> {
  java.util.List<Recommendation> findByServiceIdOrderByCreatedAtDesc(UUID serviceId);
}
