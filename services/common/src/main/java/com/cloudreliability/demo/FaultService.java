package com.cloudreliability.demo;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;

@Service
public class FaultService {
  private volatile String mode = "normal";
  private volatile Instant expires = Instant.EPOCH;
  public volatile double databaseLatency = 0;

  public void set(String mode) {
    this.mode = mode;
    this.expires = Instant.now().plusSeconds(300);
  }

  public String mode() {
    return Instant.now().isBefore(expires) ? mode : "normal";
  }

  public boolean execute() throws InterruptedException {
    String current = mode();
    databaseLatency = current.equals("database") ? 640 : 12;
    if (current.equals("cpu")) {
      long until = System.nanoTime() + 100_000_000;
      while (System.nanoTime() < until) {
        Math.sqrt(System.nanoTime());
      }
    }
    if (current.equals("memory")) {
      byte[] allocation = new byte[4 * 1024 * 1024];
      java.util.Arrays.fill(allocation, (byte) 1);
    }
    Thread.sleep(
        current.equals("latency")
            ? 900
            : current.equals("database") ? 640 : ThreadLocalRandom.current().nextInt(15, 55));
    return ThreadLocalRandom.current().nextDouble()
        < (current.equals("errors") ? 0.15 : current.equals("database") ? 0.03 : 0);
  }
}
