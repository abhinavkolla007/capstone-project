package com.cloudreliability.platform.security;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.exception.ApiException;
import com.cloudreliability.platform.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AccessService {
  private final UserAccountRepository users;
  private final CloudServiceRepository services;

  public AccessService(UserAccountRepository users, CloudServiceRepository services) {
    this.users = users;
    this.services = services;
  }

  public UserAccount current() {
    try {
      var u =
          users
              .findById(
                  UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName()))
              .orElseThrow();
      if (!u.enabled) throw new IllegalStateException();
      return u;
    } catch (Exception e) {
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Account is unavailable. Sign in again.");
    }
  }

  public void admin() {
    if (!current().role.equals("ADMIN"))
      throw new ApiException(HttpStatus.FORBIDDEN, "Administrator permission required.");
  }

  public void operator() {
    if (current().role.equals("DEVELOPER"))
      throw new ApiException(HttpStatus.FORBIDDEN, "SRE permission required.");
  }

  public boolean visible(CloudService s, UserAccount u) {
    return !u.role.equals("DEVELOPER") || s.assignedUsers.contains(u.id);
  }

  public CloudService service(UUID id) {
    var s = services.findById(id).orElseThrow(ApiException::notFound);
    if (!visible(s, current())) throw ApiException.notFound();
    return s;
  }

  public List<CloudService> services() {
    var u = current();
    return services.findAll().stream().filter(s -> visible(s, u)).toList();
  }
}
