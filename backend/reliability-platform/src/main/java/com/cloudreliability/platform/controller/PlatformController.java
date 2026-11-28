package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.dto.PlatformStatusResponse;
import com.cloudreliability.platform.service.PlatformStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {
  private final PlatformStatusService statusService;

  public PlatformController(PlatformStatusService statusService) {
    this.statusService = statusService;
  }

  /** A read-only entry point for checking the platform's installed phase. */
  @GetMapping("/status")
  public PlatformStatusResponse status() {
    return statusService.getStatus();
  }
}
