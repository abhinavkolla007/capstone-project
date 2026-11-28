package com.cloudreliability.platform.controller;

import com.cloudreliability.platform.dto.AuthDtos.*;
import com.cloudreliability.platform.security.AccessService;
import com.cloudreliability.platform.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AuthService auth;
  private final AccessService access;

  public AuthController(AuthService auth, AccessService access) {
    this.auth = auth;
    this.access = access;
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public UserView register(@Valid @RequestBody Credentials body) {
    return auth.register(body);
  }

  @PostMapping("/login")
  public Token login(@Valid @RequestBody Login body) {
    return auth.login(body);
  }

  @GetMapping("/me")
  public UserView me() {
    return AuthService.view(access.current());
  }
}
