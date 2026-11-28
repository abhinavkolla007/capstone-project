package com.cloudreliability.platform.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Rejects missing or oversized application metadata during startup. */
@Validated
@ConfigurationProperties(prefix = "platform")
public record PlatformProperties(
    @NotBlank @Size(max = 120) String name,
    @NotBlank @Size(max = 40) String version,
    @NotBlank @Size(max = 40) String environment) {}
