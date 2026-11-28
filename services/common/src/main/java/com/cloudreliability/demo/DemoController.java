package com.cloudreliability.demo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class DemoController {
  private final FaultService faults;
  private final String token;
  private final boolean enabled;

  public DemoController(
      FaultService f,
      @Value("${DEMO_TOKEN:}") String token,
      @Value("${DEMO_ENABLED:false}") boolean enabled) {
    faults = f;
    this.token = token;
    this.enabled = enabled;
  }

  public record Order(@NotBlank String item, @Min(1) @Max(100) int quantity) {}

  public record Payment(
      @NotBlank String orderId, @DecimalMin("0.01") @DecimalMax("100000") double amount) {}

  @GetMapping("/api/users")
  public Object users() throws InterruptedException {
    check();
    return List.of(Map.of("id", 1, "name", "Demo User"));
  }

  @PostMapping("/api/orders")
  public Object orders(@Valid @RequestBody Order order) throws InterruptedException {
    check();
    return Map.of("id", UUID.randomUUID(), "item", order.item(), "status", "CREATED");
  }

  @PostMapping("/api/payments")
  public Object payments(@Valid @RequestBody Payment payment) throws InterruptedException {
    check();
    return Map.of("id", UUID.randomUUID(), "status", "SIMULATED_PAYMENT");
  }

  private void check() throws InterruptedException {
    if (faults.execute())
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Controlled demo failure");
  }

  public record Fault(@NotBlank @Pattern(regexp = "normal|errors|latency|database|cpu|memory") String mode) {}

  @PutMapping("/internal/demo/faults")
  public Object fault(
      @RequestHeader(value = "X-Demo-Token", defaultValue = "") String supplied,
      @Valid @RequestBody Fault input) {
    if (!enabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    if (token.isBlank()
        || !MessageDigest.isEqual(
            token.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8)))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    if (!List.of("normal", "errors", "latency", "database", "cpu", "memory").contains(input.mode()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    faults.set(input.mode());
    return Map.of("mode", input.mode(), "expiresIn", 300);
  }
}
