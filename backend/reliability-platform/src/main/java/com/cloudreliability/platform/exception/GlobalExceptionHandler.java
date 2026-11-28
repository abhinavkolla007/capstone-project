package com.cloudreliability.platform.exception;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Uses RFC 9457 problem responses and preserves MVC status codes and headers. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private final Clock clock;

  public GlobalExceptionHandler(Clock clock) {
    this.clock = clock;
  }

  /** Avoids echoing rejected input or internal exception messages to clients. */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception exception,
      Object body,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    if (status.is5xxServerError()) {
      LOG.error("HTTP request failed", exception);
    }
    String detail =
        status.is5xxServerError()
            ? "An unexpected error occurred."
            : "The request could not be processed. Check the URL, method and input.";
    return super.handleExceptionInternal(
        exception, problem(status, detail), headers, status, request);
  }

  /** Keeps unexpected failures generic for clients while retaining server diagnostics. */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Object> handleUnexpected(Exception exception) {
    LOG.error("Unexpected request failure", exception);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred."));
  }

  @ExceptionHandler(ApiException.class)
  public ResponseEntity<Object> handleApi(ApiException e) {
    return ResponseEntity.status(e.status).body(problem(e.status, e.getMessage()));
  }

  @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
  public ResponseEntity<Object> handleConflict(Exception e) {
    return ResponseEntity.status(409)
        .body(
            problem(
                HttpStatus.CONFLICT,
                "A conflicting record already exists or a constraint was violated."));
  }

  private ProblemDetail problem(HttpStatusCode status, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty("timestamp", Instant.now(clock));
    return problem;
  }
}
