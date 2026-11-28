package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.dto.Views;
import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.security.AccessService;
import com.cloudreliability.platform.service.*;
import com.cloudreliability.platform.slo.SLOGenerationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReliabilityController {
  private final AccessService access;
  private final PlatformQueryService query;
  private final CloudServiceRepository services;
  private final TelemetryMetricRepository telemetry;
  private final SloRepository slos;
  private final SLOGenerationService generation;
  private final SloPolicyRepository policies;
  private final ReliabilityEvaluationRepository evaluations;
  private final EvaluationService evaluation;
  private final BudgetQueryService budgetQuery;

  public ReliabilityController(
      AccessService a,
      PlatformQueryService q,
      CloudServiceRepository s,
      TelemetryMetricRepository t,
      SloRepository o,
      SLOGenerationService g,
      SloPolicyRepository p,
      ReliabilityEvaluationRepository e,
      EvaluationService eval,
      BudgetQueryService budgetQuery) {
    access = a;
    query = q;
    services = s;
    telemetry = t;
    slos = o;
    generation = g;
    policies = p;
    evaluations = e;
    evaluation = eval;
    this.budgetQuery = budgetQuery;
  }

  public record ServiceInput(
      @NotBlank @Size(max = 100) String name,
      @Pattern(regexp = "[a-z][a-z0-9-]{1,60}") @NotNull String metricName,
      @NotBlank @Size(max = 40) String environment,
      @Size(max = 255) String description) {}

  public record Generate(
      @Min(7) @Max(30) int historyDays, String kind, boolean useReviewBaseline) {}

  public record PolicyInput(
      @Min(7) @Max(30) int historyDays,
      @DecimalMin("0.001") @DecimalMax("5") double safetyMargin,
      @DecimalMin("1") @DecimalMax("100") double warningBurn,
      @DecimalMin("1") @DecimalMax("1000") double criticalBurn,
      @Min(1) @Max(10000000) int minRequests,
      @DecimalMin("50") @DecimalMax("100") double minCoverage,
      @Min(1) @Max(20) int recoveryStreak) {}

  @GetMapping({"/services", "/telemetry/services"})
  public List<Views.ServiceView> services() {
    return query.services();
  }

  @GetMapping("/services/{id}")
  public Views.ServiceView service(@PathVariable UUID id) {
    return query.view(access.service(id));
  }

  @PostMapping("/services")
  @ResponseStatus(HttpStatus.CREATED)
  public Views.ServiceView create(@Valid @RequestBody ServiceInput input) {
    access.admin();
    var s = new CloudService();
    s.name = input.name();
    s.metricName = input.metricName();
    s.environment = input.environment();
    s.description = input.description();
    return query.view(services.save(s));
  }

  @GetMapping("/dashboard/summary")
  public Map<String, Object> summary() {
    return query.summary();
  }

  public record ServiceUpdate(
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Size(max = 40) String environment,
      @Size(max = 255) String description,
      boolean enabled) {}

  @PutMapping("/services/{id}")
  @Transactional
  public Views.ServiceView update(@PathVariable UUID id, @Valid @RequestBody ServiceUpdate input) {
    access.admin();
    var s = services.lockById(id).orElseThrow(ApiException::notFound);
    s.name = input.name().trim();
    s.environment = input.environment().trim();
    s.description = input.description();
    s.enabled = input.enabled();
    return query.view(services.save(s));
  }

  @GetMapping("/telemetry/{id}")
  public Views.Metric latest(@PathVariable UUID id) {
    var s = access.service(id);
    return Views.metric(
        telemetry.findFirstByServiceIdAndSourceOrderByWindowEndDesc(id, s.source).orElse(null));
  }

  @GetMapping("/telemetry/{id}/history")
  public List<Views.Metric> history(
      @PathVariable UUID id, @RequestParam(defaultValue = "24") int hours) {
    var s = access.service(id);
    if (hours < 1 || hours > 840)
      throw new ApiException(HttpStatus.BAD_REQUEST, "History must be between 1 and 840 hours.");
    var rows =
        telemetry.findByServiceIdAndSourceAndWindowEndAfterOrderByWindowEndAsc(
            id, s.source, Instant.now().minusSeconds(hours * 3600L));
    int stride = Math.max(1, (int) Math.ceil(rows.size() / 1000.0));
    List<Views.Metric> result = new ArrayList<>();
    for (int i = 0; i < rows.size(); i += stride) result.add(Views.metric(rows.get(i)));
    return result;
  }

  @GetMapping("/sli/{id}")
  public Views.Evaluation calculation(@PathVariable UUID id) {
    access.service(id);
    return Views.evaluation(evaluations.findFirstByServiceIdOrderByCreatedAtDesc(id).orElse(null));
  }

  @GetMapping({"/error-budget/{id}", "/burn-rate/{id}"})
  public List<BudgetQueryService.BudgetView> budgets(
      @PathVariable UUID id, @RequestParam(required = false) UUID sloId) {
    return budgetQuery.calculate(access.service(id), sloId);
  }

  @PostMapping("/sli/calculate/{id}")
  @Transactional
  public Views.Evaluation calculate(@PathVariable UUID id) {
    access.operator();
    var s = access.service(id);
    services.lockById(id);
    var metric =
        telemetry
            .findFirstByServiceIdAndSourceOrderByWindowEndDesc(id, s.source)
            .orElseThrow(
                () -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "No telemetry available."));
    evaluation.evaluate(s, metric);
    return calculation(id);
  }

  @GetMapping("/slo/{id}")
  public List<Views.Objective> objectives(@PathVariable UUID id) {
    access.service(id);
    return slos.findByServiceIdOrderByCreatedAtDesc(id).stream().map(Views::slo).toList();
  }

  @PostMapping("/slo/generate/{id}")
  @ResponseStatus(HttpStatus.CREATED)
  public Views.Objective generate(@PathVariable UUID id, @Valid @RequestBody Generate body) {
    access.operator();
    var service = access.service(id);
    String kind = body.kind() == null ? "AVAILABILITY" : body.kind();
    return Views.slo(
        body.useReviewBaseline()
            ? generation.generateFromReview(service, body.historyDays(), kind)
            : generation.generate(service, body.historyDays(), kind));
  }

  @PutMapping("/slo/{serviceId}/{id}/approve")
  public Views.Objective approve(@PathVariable UUID serviceId, @PathVariable UUID id) {
    access.operator();
    access.service(serviceId);
    return Views.slo(generation.approve(serviceId, id, access.current().id));
  }

  @GetMapping("/services/{id}/policy")
  public Views.Policy policy(@PathVariable UUID id) {
    access.service(id);
    return Views.policy(policies.findByServiceId(id).orElseGet(SloPolicy::new));
  }

  @PutMapping("/services/{id}/policy")
  public Views.Policy policy(@PathVariable UUID id, @Valid @RequestBody PolicyInput body) {
    access.admin();
    access.service(id);
    if (!List.of(7, 15, 30).contains(body.historyDays())
        || body.criticalBurn() <= body.warningBurn())
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Use 7/15/30 days and critical burn above warning burn.");
    var p = policies.findByServiceId(id).orElseGet(SloPolicy::new);
    p.serviceId = id;
    p.historyDays = body.historyDays();
    p.safetyMargin = body.safetyMargin();
    p.warningBurn = body.warningBurn();
    p.criticalBurn = body.criticalBurn();
    p.minRequests = body.minRequests();
    p.minCoverage = body.minCoverage();
    p.recoveryStreak = body.recoveryStreak();
    return Views.policy(policies.save(p));
  }
}
