package com.cloudreliability.platform.dto;

import java.time.Instant;

/** API metadata only; this does not claim monitored services are healthy. */
public record PlatformStatusResponse(
    String name, String version, String environment, String phase, Instant timestamp) {}
