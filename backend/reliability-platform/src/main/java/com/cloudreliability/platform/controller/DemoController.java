package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.security.AccessService;
import com.cloudreliability.platform.service.DemoDataService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/demo")
public class DemoController {
  private final AccessService access;
  private final DemoDataService demo;
  private final String token;
  private final boolean enabled;

  public DemoController(
      AccessService a,
      DemoDataService d,
      @Value("${reliability.demo-token}") String token,
      @Value("${reliability.demo-enabled}") boolean enabled) {
    access = a;
    demo = d;
    this.token = token;
    this.enabled = enabled;
  }

  public record Fault(@NotBlank @Pattern(regexp = "normal|errors|latency|database|cpu|memory") String mode) {}

  @PostMapping("/services/{id}/fault")
  public Map<String, String> fault(@PathVariable UUID id, @Valid @RequestBody Fault f) throws Exception {
    access.operator();
    if (!enabled) throw ApiException.notFound();
    var s = access.service(id);
    if (s.source.equals("DEMO")) {
      demo.setFault(id, f.mode());
      return Map.of(
          "message",
          "Review scenario scheduled for the next collection tick. Resets after five minutes.");
    }
    if (!List.of("user-service", "order-service", "payment-service").contains(s.metricName))
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Fault controls are restricted to bundled demo services.");
    if (!List.of("normal", "errors", "latency", "database", "cpu", "memory").contains(f.mode()))
      throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown fault mode.");
    var request =
        HttpRequest.newBuilder(URI.create("http://" + s.metricName + ":8080/internal/demo/faults"))
            .timeout(Duration.ofSeconds(5))
            .header("X-Demo-Token", token)
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString("{\"mode\":\"" + f.mode() + "\"}"))
            .build();
    var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 200)
      throw new ApiException(HttpStatus.BAD_GATEWAY, "Demo service rejected the control request.");
    return Map.of("message", "Fault enabled for five minutes. Observe the next telemetry windows.");
  }
}
