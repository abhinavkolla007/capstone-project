package com.cloudreliability.platform.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloudreliability.platform.config.PlatformProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PlatformStatusServiceTest {
  @Test
  void statusUsesConfigurationAndUtcClock() {
    Instant now = Instant.parse("2026-09-25T10:00:00Z");
    PlatformStatusService service =
        new PlatformStatusService(
            new PlatformProperties("Test platform", "test-version", "test"),
            Clock.fixed(now, ZoneOffset.UTC));

    var status = service.getStatus();

    assertThat(status.name()).isEqualTo("Test platform");
    assertThat(status.version()).isEqualTo("test-version");
    assertThat(status.environment()).isEqualTo("test");
    assertThat(status.phase()).isEqualTo("RELIABILITY_PLATFORM");
    assertThat(status.timestamp()).isEqualTo(now);
  }
}
