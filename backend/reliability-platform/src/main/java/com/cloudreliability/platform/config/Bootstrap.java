package com.cloudreliability.platform.config;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.cloudreliability.platform.service.DemoDataService;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Bootstrap implements CommandLineRunner {
  private final UserAccountRepository users;
  private final CloudServiceRepository services;
  private final PasswordEncoder passwords;
  private final DemoDataService demo;
  private final String email, password;

  public Bootstrap(
      UserAccountRepository u,
      CloudServiceRepository s,
      PasswordEncoder p,
      DemoDataService d,
      @Value("${reliability.bootstrap-email}") String email,
      @Value("${reliability.bootstrap-password}") String password) {
    users = u;
    services = s;
    passwords = p;
    demo = d;
    this.email = email;
    this.password = password;
  }

  public void run(String... args) {
    if (email.isBlank() || password.isBlank()) return;
    if (password.length() < 12
        || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new IllegalStateException(
          "Bootstrap password must be 12+ characters and at most 72 UTF-8 bytes.");
    var admin =
        users
            .findByEmail(email.toLowerCase(Locale.ROOT))
            .orElseGet(
                () -> {
                  var u = new UserAccount();
                  u.email = email.toLowerCase(Locale.ROOT);
                  u.passwordHash = passwords.encode(password);
                  u.role = "ADMIN";
                  return users.save(u);
                });
    for (String name : List.of("user", "order", "payment")) {
      if (services.findAll().stream().noneMatch(s -> s.metricName.equals(name + "-service"))) {
        var s = new CloudService();
        s.name = Character.toUpperCase(name.charAt(0)) + name.substring(1) + " Service";
        s.metricName = name + "-service";
        s.description = "Live OpenTelemetry / Prometheus metrics";
        services.save(s);
      }
    }
    if (admin.role.equals("ADMIN")) demo.seed(admin.id);
  }
}
