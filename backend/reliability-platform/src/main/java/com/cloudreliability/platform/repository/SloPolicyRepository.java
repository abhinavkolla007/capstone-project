package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.SloPolicy;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SloPolicyRepository extends JpaRepository<SloPolicy, UUID> {
  java.util.Optional<SloPolicy> findByServiceId(UUID serviceId);
}
