package com.cloudreliability.platform.repository;

import com.cloudreliability.platform.entity.CloudResource;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CloudResourceRepository extends JpaRepository<CloudResource, UUID> {
  java.util.List<CloudResource> findByServiceId(UUID serviceId);
}
