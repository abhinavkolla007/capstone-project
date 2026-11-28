package com.cloudreliability.platform.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {
  private final MockMvc mvc =
      MockMvcBuilders.standaloneSetup(new TestController())
          .setControllerAdvice(new GlobalExceptionHandler(Clock.systemUTC()))
          .build();

  @Test
  void unexpectedFailuresDoNotLeakInternalMessages() throws Exception {
    mvc.perform(get("/test/failure"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.status").value(500))
        .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
        .andExpect(content().string(not(containsString("internal-diagnostic"))));
  }

  @Test
  void invalidInputIsBadRequestWithoutEchoingValues() throws Exception {
    mvc.perform(
            post("/test/input").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.timestamp").isNotEmpty())
        .andExpect(jsonPath("$.trace").doesNotExist());
  }

  // These routes exist only in standalone test setup, never in the application.
  @RestController
  static class TestController {
    @GetMapping("/test/failure")
    public void fail() {
      throw new IllegalStateException("internal-diagnostic");
    }

    @PostMapping("/test/input")
    public void input(@Valid @RequestBody TestInput input) {}
  }

  record TestInput(@NotBlank String name) {}
}
