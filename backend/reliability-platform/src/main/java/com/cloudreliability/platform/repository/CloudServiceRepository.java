package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.CloudService;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CloudServiceRepository extends JpaRepository<CloudService, UUID> {
  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select s from CloudService s where s.id = :id")
  java.util.Optional<CloudService> lockById(
      @org.springframework.data.repository.query.Param("id") UUID id);
}
