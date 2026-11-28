package com.cloudreliability.platform;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.test.context.ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser
@SpringBootTest
@AutoConfigureMockMvc
class PlatformApiTest {
  @Autowired private MockMvc mvc;

  @Test
  void statusIsAvailableWithoutDatabase() throws Exception {
    mvc.perform(get("/api/platform/status"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phase").value("RELIABILITY_PLATFORM"))
        .andExpect(jsonPath("$.version").value("1.0.0-SNAPSHOT"))
        .andExpect(jsonPath("$.timestamp").isNotEmpty());
  }

  @Test
  void healthAndProbesAreAvailableWithoutDetails() throws Exception {
    for (String path :
        new String[] {
          "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"
        }) {
      mvc.perform(get(path))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("UP"))
          .andExpect(jsonPath("$.components").doesNotExist());
    }
  }

  @Test
  void unknownRoutesHaveProblemResponses() throws Exception {
    mvc.perform(get("/api/missing"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.timestamp").isNotEmpty())
        .andExpect(jsonPath("$.trace").doesNotExist());
  }

  @Test
  void wrongMethodPreservesHttpStatusAndAllowHeader() throws Exception {
    mvc.perform(post("/api/platform/status"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().string("Allow", containsString("GET")))
        .andExpect(jsonPath("$.status").value(405));
  }

  @Test
  void internalActuatorEndpointsAreNotExposed() throws Exception {
    for (String path :
        new String[] {"/actuator/env", "/actuator/configprops", "/actuator/heapdump"}) {
      mvc.perform(get(path)).andExpect(status().isNotFound());
    }
  }

  @Test
  void unsupportedRepresentationIsNotAServerError() throws Exception {
    mvc.perform(get("/api/platform/status").accept("application/xml"))
        .andExpect(status().isNotAcceptable());
  }
}
