package com.cloudreliability.platform.cloud;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.*;

/** Optional read-only EC2 adapter. AWS SDK uses IAM roles/default credential providers. */
@Service
public class CloudWatchService {
  public record Point(Instant timestamp, Double cpuPercent) {}

  public List<Point> cpu(String region, String instanceId) {
    try (var client =
        CloudWatchClient.builder()
            .region(Region.of(region))
            .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(10)))
            .build()) {
      return client
          .getMetricStatistics(
              GetMetricStatisticsRequest.builder()
                  .namespace("AWS/EC2")
                  .metricName("CPUUtilization")
                  .dimensions(Dimension.builder().name("InstanceId").value(instanceId).build())
                  .startTime(Instant.now().minusSeconds(3600))
                  .endTime(Instant.now())
                  .period(300)
                  .statistics(Statistic.AVERAGE)
                  .build())
          .datapoints()
          .stream()
          .sorted(Comparator.comparing(Datapoint::timestamp))
          .map(p -> new Point(p.timestamp(), p.average()))
          .toList();
    }
  }
}
