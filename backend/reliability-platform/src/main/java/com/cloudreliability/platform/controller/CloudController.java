package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.cloud.CloudWatchService;
import com.cloudreliability.platform.entity.CloudResource;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.CloudResourceRepository;
import com.cloudreliability.platform.security.AccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cloud-resources")
public class CloudController {
  private final AccessService access;
  private final CloudResourceRepository resources;
  private final CloudWatchService cloudwatch;

  public CloudController(
      AccessService access, CloudResourceRepository resources, CloudWatchService cloudwatch) {
    this.access = access;
    this.resources = resources;
    this.cloudwatch = cloudwatch;
  }

  public record ResourceView(
      UUID id,
      UUID serviceId,
      String provider,
      String resourceType,
      String externalId,
      String region) {}

  public record ResourceInput(
      @NotNull UUID serviceId,
      @Pattern(regexp = "i-[a-f0-9]{8,17}") @NotNull String instanceId,
      @Pattern(regexp = "[a-z]{2}-[a-z]+-[0-9]") @NotNull String region) {}

  private ResourceView view(CloudResource r) {
    return new ResourceView(r.id, r.serviceId, r.provider, r.resourceType, r.externalId, r.region);
  }

  @GetMapping
  public List<ResourceView> list(@RequestParam UUID serviceId) {
    access.service(serviceId);
    return resources.findByServiceId(serviceId).stream().map(this::view).toList();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ResourceView register(@Valid @RequestBody ResourceInput input) {
    access.admin();
    access.service(input.serviceId());
    var r = new CloudResource();
    r.serviceId = input.serviceId();
    r.provider = "AWS";
    r.resourceType = "EC2";
    r.externalId = input.instanceId();
    r.region = input.region();
    return view(resources.save(r));
  }

  @GetMapping("/{id}/cpu")
  public List<CloudWatchService.Point> cpu(@PathVariable UUID id) {
    var r = resources.findById(id).orElseThrow(ApiException::notFound);
    access.service(r.serviceId);
    try {
      return cloudwatch.cpu(r.region, r.externalId);
    } catch (Exception e) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "CloudWatch is unavailable. Check the configured IAM role, region and instance ID.");
    }
  }
}
