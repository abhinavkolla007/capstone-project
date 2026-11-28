package com.cloudreliability.platform.service;

import com.cloudreliability.platform.dto.AuthDtos.*;
import com.cloudreliability.platform.entity.UserAccount;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.UserAccountRepository;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private final UserAccountRepository users;
  private final PasswordEncoder passwords;
  private final JwtEncoder encoder;
  private final Map<String, Attempt> attempts = new LinkedHashMap<>();

  private record Attempt(int count, Instant until) {}

  public AuthService(UserAccountRepository users, PasswordEncoder passwords, JwtEncoder encoder) {
    this.users = users;
    this.passwords = passwords;
    this.encoder = encoder;
  }

  @Transactional
  public UserView register(Credentials c) {
    if (c.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
    String email = c.email().toLowerCase(Locale.ROOT).trim();
    if (users.findByEmail(email).isPresent())
      throw new ApiException(HttpStatus.CONFLICT, "An account already exists.");
    var u = new UserAccount();
    u.email = email;
    u.passwordHash = passwords.encode(c.password());
    users.save(u);
    return view(u);
  }

  public synchronized Token login(Login c) {
    String email = c.email().toLowerCase(Locale.ROOT).trim();
    Instant now = Instant.now();
    attempts.entrySet().removeIf(e -> e.getValue().until().isBefore(now));
    Attempt a = attempts.get(email);
    if (a != null && a.count() >= 10)
      throw new ApiException(
          HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in 15 minutes.");
    var user = users.findByEmail(email);
    boolean ok =
        user.isPresent()
            && user.get().enabled
            && c.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
            && passwords.matches(c.password(), user.get().passwordHash);
    if (!ok) {
      if (attempts.size() > 10000) attempts.clear();
      attempts.put(
          email,
          new Attempt(a == null ? 1 : a.count() + 1, a == null ? now.plusSeconds(900) : a.until()));
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    }
    attempts.remove(email);
    var u = user.get();
    if (c.consoleRole() != null && !c.consoleRole().equals(u.role))
      throw new ApiException(
          HttpStatus.FORBIDDEN,
          "This account does not have access to this sign-in console. Choose the console for your assigned role.");
    var claims =
        JwtClaimsSet.builder()
            .issuer("cloud-reliability")
            .audience(List.of("reliability-api"))
            .subject(u.id.toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(3600))
            .build();
    String token =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    return new Token(token, 3600, view(u));
  }

  public static UserView view(UserAccount u) {
    return new UserView(u.id, u.email, u.role);
  }
}
