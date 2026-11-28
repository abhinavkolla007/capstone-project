package com.cloudreliability.platform;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cloudreliability.platform.entity.*;
import com.cloudreliability.platform.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkspaceWorkflowTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired UserAccountRepository users;
  @Autowired CloudServiceRepository services;
  @Autowired AlertRepository alerts;
  @Autowired IncidentRepository incidents;
  @Autowired RecommendationRepository recommendations;

  record Account(UUID id, String token) {}

  Account account(String role) throws Exception {
    String email = UUID.randomUUID() + "@example.com";
    String body =
        json.writeValueAsString(Map.of("email", email, "password", "Workspace-test-passphrase-42"));
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated());
    var user = users.findByEmail(email).orElseThrow();
    user.role = role;
    users.save(user);
    var response =
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return new Account(user.id, json.readTree(response).path("accessToken").asText());
  }

  CloudService service() {
    var s = new CloudService();
    s.name = "Workflow service";
    s.metricName = "workflow-" + UUID.randomUUID();
    return services.save(s);
  }

  @Test
  void malformedOperatorInputsReturnBadRequest() throws Exception {
    var admin = account("ADMIN");
    for (String route : List.of("/api/users/" + UUID.randomUUID() + "/role",
        "/api/recommendations/" + UUID.randomUUID() + "/review")) {
      mvc.perform(put(route).header("Authorization", "Bearer " + admin.token())
          .contentType(MediaType.APPLICATION_JSON).content("{}"))
          .andExpect(status().isBadRequest());
    }
    mvc.perform(post("/api/demo/services/" + UUID.randomUUID() + "/fault")
        .header("Authorization", "Bearer " + admin.token())
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void incidentListIsNewestFirstAcrossServices() throws Exception {
    var admin = account("ADMIN");
    var first = service();
    var second = service();
    var old = new Incident();
    old.serviceId = first.id;
    old.title = "Older incident";
    old.createdAt = java.time.Instant.now().minusSeconds(86400);
    incidents.save(old);
    var recent = new Incident();
    recent.serviceId = second.id;
    recent.title = "Newest incident";
    incidents.save(recent);
    String body = mvc.perform(get("/api/incidents").header("Authorization", "Bearer " + admin.token()))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    var times = new ArrayList<java.time.Instant>();
    for (var item : json.readTree(body)) times.add(java.time.Instant.parse(item.path("startedAt").asText()));
    assertThat(times).isSortedAccordingTo(Comparator.reverseOrder());
  }

  @Test
  void serviceEditsPersistAndDevelopersCannotEdit() throws Exception {
    var admin = account("ADMIN");
    var dev = account("DEVELOPER");
    var s = service();
    String update =
        json.writeValueAsString(
            Map.of(
                "name",
                "Updated service",
                "environment",
                "staging",
                "description",
                "Operator managed",
                "enabled",
                false));
    mvc.perform(
            put("/api/services/" + s.id)
                .header("Authorization", "Bearer " + dev.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(update))
        .andExpect(status().isForbidden());
    mvc.perform(
            put("/api/services/" + s.id)
                .header("Authorization", "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(update))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enabled").value(false));
    var saved = services.findById(s.id).orElseThrow();
    assertThat(saved.name).isEqualTo("Updated service");
    assertThat(saved.metricName).isEqualTo(s.metricName);
    assertThat(saved.enabled).isFalse();
  }

  @Test
  void assignmentsCanBeViewedAndRevokedWithoutChangingTheToken() throws Exception {
    var admin = account("ADMIN");
    var dev = account("DEVELOPER");
    var s = service();
    String route = "/api/services/" + s.id + "/assignments/" + dev.id();
    mvc.perform(put(route).header("Authorization", "Bearer " + admin.token()))
        .andExpect(status().isOk());
    mvc.perform(
            get("/api/users/" + dev.id() + "/assignments")
                .header("Authorization", "Bearer " + admin.token()))
        .andExpect(status().isOk())
        .andExpect(content().json("[\"" + s.id + "\"]"));
    mvc.perform(
            get("/api/users/" + dev.id() + "/assignments")
                .header("Authorization", "Bearer " + dev.token()))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/services/" + s.id).header("Authorization", "Bearer " + dev.token()))
        .andExpect(status().isOk());
    mvc.perform(delete(route).header("Authorization", "Bearer " + admin.token()))
        .andExpect(status().isOk());
    mvc.perform(get("/api/services/" + s.id).header("Authorization", "Bearer " + dev.token()))
        .andExpect(status().isNotFound());
  }

  @Test
  void policyValidationPreservesTheLastSavedValues() throws Exception {
    var admin = account("ADMIN");
    var s = service();
    String route = "/api/services/" + s.id + "/policy";
    var policy =
        new HashMap<String, Object>(
            Map.of(
                "historyDays",
                15,
                "safetyMargin",
                0.05,
                "warningBurn",
                2,
                "criticalBurn",
                10,
                "minRequests",
                100,
                "minCoverage",
                90,
                "recoveryStreak",
                3));
    mvc.perform(
            put(route)
                .header("Authorization", "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(policy)))
        .andExpect(status().isOk());
    policy.put("criticalBurn", 1);
    mvc.perform(
            put(route)
                .header("Authorization", "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(policy)))
        .andExpect(status().isBadRequest());
    mvc.perform(get(route).header("Authorization", "Bearer " + admin.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.criticalBurn").value(10));
  }

  @Test
  void incidentActionsPersistAndRespectLifecycle() throws Exception {
    var sre = account("SRE");
    var s = service();
    var i = new Incident();
    i.serviceId = s.id;
    i.title = "Test incident";
    incidents.save(i);
    var a = new Alert();
    a.serviceId = s.id;
    a.incidentId = i.id;
    a.conditionKey = "WORKFLOW";
    a.message = "Test alert";
    a.severity = "WARNING";
    alerts.save(a);
    String path = "/api/alerts/" + a.id + "/acknowledge";
    mvc.perform(put(path).header("Authorization", "Bearer " + sre.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
    mvc.perform(put(path).header("Authorization", "Bearer " + sre.token()))
        .andExpect(status().isOk());
    a = alerts.findById(a.id).orElseThrow();
    a.status = "RESOLVED";
    alerts.save(a);
    mvc.perform(put(path).header("Authorization", "Bearer " + sre.token()))
        .andExpect(status().isConflict());
    var r = new Recommendation();
    r.serviceId = s.id;
    r.incidentId = i.id;
    r.possibleCause = "Database pressure";
    r.action = "Inspect queries";
    r.confidence = "MEDIUM";
    recommendations.save(r);
    mvc.perform(
            put("/api/recommendations/" + r.id + "/review")
                .header("Authorization", "Bearer " + sre.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DISMISSED\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DISMISSED"));
    assertThat(recommendations.findById(r.id).orElseThrow().reviewedBy).isEqualTo(sre.id());
  }
}
