package com.cloudreliability.platform.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfiguration {

  /** One injectable UTC clock makes time-based behavior deterministic in tests. */
  @Bean
  public Clock platformClock() {
    return Clock.systemUTC();
  }
}
