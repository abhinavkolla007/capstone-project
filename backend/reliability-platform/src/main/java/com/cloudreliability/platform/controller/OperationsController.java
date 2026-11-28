package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.dto.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.security.AccessService;
import com.cloudreliability.platform.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class OperationsController {
  private final AccessService access;
  private final AlertRepository alerts;
  private final IncidentRepository incidents;
  private final RecommendationRepository recommendations;
  private final UserAccountRepository users;
  private final CloudServiceRepository services;

  public OperationsController(
      AccessService a,
      AlertRepository b,
      IncidentRepository i,
      RecommendationRepository r,
      UserAccountRepository u,
      CloudServiceRepository s) {
    access = a;
    alerts = b;
    incidents = i;
    recommendations = r;
    users = u;
    services = s;
  }

  @GetMapping("/alerts")
  public List<Views.AlertView> alerts() {
    return access.services().stream()
        .flatMap(s -> alerts.findByServiceIdOrderByCreatedAtDesc(s.id).stream())
        .sorted(
            Comparator.comparing((com.cloudreliability.platform.entity.Alert a) -> a.createdAt)
                .reversed())
        .limit(200)
        .map(Views::alert)
        .toList();
  }

  @GetMapping("/alerts/{id}")
  public Views.AlertView alert(@PathVariable UUID id) {
    var a = alerts.findById(id).orElseThrow(ApiException::notFound);
    access.service(a.serviceId);
    return Views.alert(a);
  }

  @PutMapping("/alerts/{id}/acknowledge")
  @Transactional
  public Views.AlertView acknowledge(@PathVariable UUID id) {
    access.operator();
    var a = alerts.findById(id).orElseThrow(ApiException::notFound);
    access.service(a.serviceId);
    if (a.status.equals("RESOLVED"))
      throw new ApiException(HttpStatus.CONFLICT, "Alert has already resolved.");
    if (a.status.equals("OPEN")) {
      a.status = "ACKNOWLEDGED";
      a.acknowledgedBy = access.current().id;
      a.acknowledgedAt = Instant.now();
      alerts.save(a);
    }
    return Views.alert(a);
  }

  @GetMapping("/incidents")
  public List<Views.IncidentView> incidents() {
    return access.services().stream()
        .flatMap(s -> incidents.findByServiceIdOrderByCreatedAtDesc(s.id).stream())
        .sorted(Comparator.comparing((com.cloudreliability.platform.entity.Incident i) -> i.createdAt).reversed())
        .limit(200)
        .map(Views::incident)
        .toList();
  }

  @GetMapping("/incidents/{id}")
  public Views.IncidentView incident(@PathVariable UUID id) {
    var i = incidents.findById(id).orElseThrow(ApiException::notFound);
    access.service(i.serviceId);
    return Views.incident(i);
  }

  @GetMapping("/recommendations/{id}")
  public List<Views.Advice> recommendations(@PathVariable UUID id) {
    access.service(id);
    return recommendations.findByServiceIdOrderByCreatedAtDesc(id).stream()
        .limit(100)
        .map(Views::advice)
        .toList();
  }

  public record Review(@NotBlank @Pattern(regexp = "ACCEPTED|DISMISSED") String status) {}

  @PutMapping("/recommendations/{id}/review")
  public Views.Advice review(@PathVariable UUID id, @Valid @RequestBody Review body) {
    access.operator();
    var r = recommendations.findById(id).orElseThrow(ApiException::notFound);
    access.service(r.serviceId);
    if (!List.of("ACCEPTED", "DISMISSED").contains(body.status()))
      throw new ApiException(HttpStatus.BAD_REQUEST, "Choose ACCEPTED or DISMISSED.");
    r.status = body.status();
    r.reviewedAt = Instant.now();
    r.reviewedBy = access.current().id;
    return Views.advice(recommendations.save(r));
  }

  @GetMapping("/users")
  public List<AuthDtos.UserView> users() {
    access.admin();
    return users.findAll().stream().map(AuthService::view).toList();
  }

  public record Role(@NotBlank @Pattern(regexp = "ADMIN|SRE|DEVELOPER") String role) {}

  @PutMapping("/users/{id}/role")
  public AuthDtos.UserView role(@PathVariable UUID id, @Valid @RequestBody Role input) {
    access.admin();
    if (id.equals(access.current().id))
      throw new ApiException(
          HttpStatus.CONFLICT, "Use another administrator to change your own role.");
    if (!List.of("ADMIN", "SRE", "DEVELOPER").contains(input.role()))
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid role.");
    var u = users.findById(id).orElseThrow(ApiException::notFound);
    u.role = input.role();
    return AuthService.view(users.save(u));
  }

  @PutMapping("/services/{id}/assignments/{userId}")
  @Transactional
  public void assign(@PathVariable UUID id, @PathVariable UUID userId) {
    access.admin();
    if (!users.existsById(userId)) throw ApiException.notFound();
    var s = services.lockById(id).orElseThrow(ApiException::notFound);
    s.assignedUsers.add(userId);
    services.save(s);
  }

  @DeleteMapping("/services/{id}/assignments/{userId}")
  @Transactional
  public void unassign(@PathVariable UUID id, @PathVariable UUID userId) {
    access.admin();
    var s = services.lockById(id).orElseThrow(ApiException::notFound);
    s.assignedUsers.remove(userId);
    services.save(s);
  }

  @GetMapping("/users/{id}/assignments")
  public List<UUID> assignments(@PathVariable UUID id) {
    access.admin();
    if (!users.existsById(id)) throw ApiException.notFound();
    return services.findAll().stream()
        .filter(s -> s.assignedUsers.contains(id))
        .map(s -> s.id)
        .toList();
  }
}
