package com.cloudreliability.platform.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public class AuthDtos {
  public record Credentials(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 12, max = 72) String password) {}

  public record Login(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(max = 72) String password,
      @Pattern(regexp = "ADMIN|SRE|DEVELOPER") String consoleRole) {}

  public record UserView(UUID id, String email, String role) {}

  public record Token(String accessToken, long expiresIn, UserView user) {}
}
