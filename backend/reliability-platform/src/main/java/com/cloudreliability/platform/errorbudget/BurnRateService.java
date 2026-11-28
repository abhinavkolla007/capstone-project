package com.cloudreliability.platform.errorbudget;

import org.springframework.stereotype.Service;

@Service
public class BurnRateService {
  public Double calculate(double total, double bad, double target) {
    if (!Double.isFinite(total)
        || !Double.isFinite(bad)
        || !Double.isFinite(target)
        || total < 0
        || bad < 0
        || bad > total
        || target <= 0
        || target >= 100) throw new IllegalArgumentException("Invalid burn inputs");
    return total == 0 ? null : (bad / total) / (1 - target / 100);
  }
}
