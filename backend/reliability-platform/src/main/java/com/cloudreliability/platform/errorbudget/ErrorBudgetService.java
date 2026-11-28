package com.cloudreliability.platform.errorbudget;

import org.springframework.stereotype.Service;

@Service
public class ErrorBudgetService {
  public record Budget(
      double allowed, double consumed, double remaining, double remainingPercent) {}

  public Budget calculate(double total, double bad, double target) {
    if (!Double.isFinite(total)
        || !Double.isFinite(bad)
        || !Double.isFinite(target)
        || total <= 0
        || bad < 0
        || bad > total
        || target <= 0
        || target >= 100) throw new IllegalArgumentException("Invalid budget inputs");
    double allowed = total * (1 - target / 100);
    return new Budget(allowed, bad, allowed - bad, 100 * (allowed - bad) / allowed);
  }

  public double allowedDowntimeMinutes(int days, double target) {
    if (days <= 0 || target <= 0 || target >= 100) throw new IllegalArgumentException();
    return days * 1440.0 * (1 - target / 100);
  }
}
