package com.cloudreliability.platform.service;

import com.cloudreliability.platform.config.PlatformProperties;
import com.cloudreliability.platform.dto.PlatformStatusResponse;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class PlatformStatusService {
  private final PlatformProperties properties;
  private final Clock clock;

  public PlatformStatusService(PlatformProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
  }

  /** Builds the status response without exposing secrets or infrastructure settings. */
  public PlatformStatusResponse getStatus() {
    return new PlatformStatusResponse(
        properties.name(),
        properties.version(),
        properties.environment(),
        "RELIABILITY_PLATFORM",
        Instant.now(clock));
  }
}
