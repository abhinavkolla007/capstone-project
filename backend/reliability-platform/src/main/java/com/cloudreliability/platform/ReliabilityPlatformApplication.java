package com.cloudreliability.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Starts the API and discovers components beneath this package. */
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
@ConfigurationPropertiesScan
public class ReliabilityPlatformApplication {

  public static void main(String[] args) {
    SpringApplication.run(ReliabilityPlatformApplication.class, args);
  }
}
