package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired UserAccountRepository users;
  @Autowired CloudServiceRepository services;

  @Test
  void unauthenticatedRequestsAreRejected() throws Exception {
    mvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ADMIN", "SRE", "DEVELOPER"})
  void consoleLoginRequiresTheAssignedRole(String role) throws Exception {
    String email = "console-" + UUID.randomUUID() + "@example.com";
    String password = "Console-test-passphrase-42";
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email", email, "password", password))))
        .andExpect(status().isCreated());
    var account = users.findByEmail(email).orElseThrow();
    account.role = role;
    users.save(account);
    for (String console : List.of("ADMIN", "SRE", "DEVELOPER")) {
      var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsString(Map.of("email", email, "password", password, "consoleRole", console))));
      if (console.equals(role)) {
        String body = result.andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value(role))
            .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).path("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(role));
      } else {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.accessToken").doesNotExist());
      }
    }
    assertThat(users.findByEmail(email).orElseThrow().role).isEqualTo(role);
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email", email, "password", "Incorrect-password", "consoleRole", "ADMIN"))))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Invalid email or password."));
  }

  @Test
  void unknownConsoleIsRejected() throws Exception {
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"test@example.com\",\"password\":\"Some-password-42\",\"consoleRole\":\"OWNER\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.accessToken").doesNotExist());
  }

  @Test
  void personalCredentialsRejectDuplicatesAndWrongPasswords() throws Exception {
    String email = "personal-" + UUID.randomUUID() + "@example.com";
    String body =
        json.writeValueAsString(Map.of("email", email, "password", "Personal-test-passphrase-42"));
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated());
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict());
    mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("email", email, "password", "Wrong-test-passphrase-42"))))
        .andExpect(status().isUnauthorized());
    String response =
        mvc.perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of(
                                "email",
                                email.toUpperCase(Locale.ROOT),
                                "password",
                                "Personal-test-passphrase-42"))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String token = json.readTree(response).path("accessToken").asText();
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("email", email, "password", "é".repeat(40)))))
        .andExpect(status().isUnauthorized());
    mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(email))
        .andExpect(jsonPath("$.role").value("DEVELOPER"));
    mvc.perform(get("/api/services").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(content().json("[]"));
  }

  @Test
  void registrationCannotEscalateOrViewUnassignedServices() throws Exception {
    String email = "developer-" + UUID.randomUUID() + "@example.com";
    String body =
        json.writeValueAsString(
            Map.of("email", email, "password", "Testing-only-password-123", "role", "ADMIN"));
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("DEVELOPER"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
    var stored = users.findByEmail(email).orElseThrow();
    assertThat(stored.passwordHash).startsWith("$2a$");
    String login =
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String jwt = json.readTree(login).path("accessToken").asText();
    var s = new CloudService();
    s.name = "Private";
    s.metricName = "private-" + UUID.randomUUID();
    services.save(s);
    mvc.perform(get("/api/services/" + s.id).header("Authorization", "Bearer " + jwt))
        .andExpect(status().isNotFound());
    mvc.perform(
            post("/api/services")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Blocked\",\"metricName\":\"blocked-service\",\"environment\":\"test\"}"))
        .andExpect(status().isForbidden());
    s.assignedUsers.add(stored.id);
    services.save(s);
    mvc.perform(get("/api/services/" + s.id).header("Authorization", "Bearer " + jwt))
        .andExpect(status().isOk());
    mvc.perform(get("/api/services").header("Authorization", "Bearer " + jwt + "tampered"))
        .andExpect(status().isUnauthorized());
  }
}
