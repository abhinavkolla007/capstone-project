package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;

import com.cloudreliability.platform.anomaly.*;
import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.errorbudget.*;
import com.cloudreliability.platform.sli.*;
import com.cloudreliability.platform.slo.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ReliabilityEngineTest {
  private TelemetryMetric point(double n, double f, double p95, Instant end) {
    var m = new TelemetryMetric();
    m.requests = n;
    m.failures = f;
    m.p95 = p95;
    m.windowEnd = end;
    m.quality = "VALID";
    return m;
  }

  @Test
  void weightedSliIsNotAverageOfPercentages() {
    var s =
        new SLIService()
            .calculate(List.of(point(100, 10, 1, Instant.now()), point(9900, 0, 1, Instant.now())));
    assertThat(s.availability()).isCloseTo(99.9, within(.00001));
  }

  @Test
  void zeroTrafficHasNoAvailability() {
    assertThat(new SLIService().calculate(List.of()).availability()).isNull();
  }

  @Test
  void errorBudgetSupportsOverspend() {
    var b = new ErrorBudgetService().calculate(100000, 220, 99.9);
    assertThat(b.allowed()).isCloseTo(100, within(.00001));
    assertThat(b.remaining()).isCloseTo(-120, within(.00001));
    assertThat(b.remainingPercent()).isCloseTo(-120, within(.00001));
  }

  @Test
  void downtimeEquivalentIs432Minutes() {
    assertThat(new ErrorBudgetService().allowedDowntimeMinutes(30, 99.9))
        .isCloseTo(43.2, within(.00001));
  }

  @Test
  void burnMatchesHandCalculation() {
    assertThat(new BurnRateService().calculate(100000, 220, 99.9)).isCloseTo(2.2, within(.00001));
  }

  @Test
  void noTrafficAndInvalidTargetsHandled() {
    assertThat(new BurnRateService().calculate(0, 0, 99.9)).isNull();
    assertThatThrownBy(() -> new BurnRateService().calculate(100, 1, 100))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ErrorBudgetService().calculate(100, 110, 99))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void recommendationUsesMeasuredHistory() {
    var g = new SLOGenerationService(null, null, null, null, null, Clock.systemUTC());
    assertThat(g.recommendTarget(99.96, .05)).isCloseTo(99.91, within(.011));
    assertThat(g.recommendTarget(99.2, .1)).isLessThan(99.2);
  }

  @Test
  void spikeDetectedEvenWithConstantBaseline() {
    Instant now = Instant.now();
    var b = new ArrayList<TelemetryMetric>();
    for (int n = 1; n <= 6; n++) b.add(point(1000, 0, 200, now.minusSeconds(n * 60)));
    assertThat(new AnomalyDetectionService().detect(b, point(1000, 0, 900, now)).detected())
        .isTrue();
    assertThat(new AnomalyDetectionService().detect(b, point(1000, 0, 205, now)).detected())
        .isFalse();
  }

  @Test
  void nearestRankPercentileIsExplainable() {
    assertThat(new SLIService().percentile(List.of(1.0, 2.0, 3.0, 4.0, 100.0), .95)).isEqualTo(100);
  }
}
