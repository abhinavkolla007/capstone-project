package com.cloudreliability.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class PlatformPropertiesTest {
  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(TestConfiguration.class)
          .withPropertyValues(
              "platform.name=Test", "platform.version=1", "platform.environment=local");

  @Test
  void validMetadataBinds() {
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean(PlatformProperties.class).environment()).isEqualTo("local");
        });
  }

  @Test
  void blankMetadataPreventsStartup() {
    runner.withPropertyValues("platform.name=").run(context -> assertThat(context).hasFailed());
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(PlatformProperties.class)
  static class TestConfiguration {}
}
