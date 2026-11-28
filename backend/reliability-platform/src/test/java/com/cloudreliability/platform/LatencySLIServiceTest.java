package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;

import com.cloudreliability.platform.entity.TelemetryMetric;
import com.cloudreliability.platform.sli.LatencySLIService;
import java.util.List;
import org.junit.jupiter.api.Test;

class LatencySLIServiceTest {
  @Test
  void histogramAggregationWeightsRequestsInsteadOfAveragingPercentiles() {
    var small = new TelemetryMetric();
    small.quality = "VALID";
    small.buckets = "{\"100\":1,\"250\":2,\"500\":10,\"+Inf\":10}";
    var large = new TelemetryMetric();
    large.quality = "VALID";
    large.buckets = "{\"100\":940,\"250\":985,\"500\":990,\"+Inf\":990}";
    var engine = new LatencySLIService();
    assertThat(engine.good(List.of(small, large), 250)).isEqualTo(987);
    assertThat(engine.recommendThreshold(List.of(small, large))).isEqualTo(500);
  }

  @Test
  void missingHistogramHasNoTarget() {
    assertThat(new LatencySLIService().recommendThreshold(List.of())).isNull();
  }
}
