package com.cloudreliability.platform.cloud;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import javax.net.ssl.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Reads only pods in the platform namespace using its Kubernetes service account. */
@Service
public class KubernetesHealthService {
  public record Health(int readyPods, int totalPods, int readyContainers, int totalContainers) {}

  private final boolean enabled;
  private final ObjectMapper json;

  public KubernetesHealthService(
      @Value("${KUBERNETES_ENABLED:false}") boolean enabled, ObjectMapper json) {
    this.enabled = enabled;
    this.json = json;
  }

  public Health read(String serviceName) throws Exception {
    if (!enabled) return null;
    Path directory = Path.of("/var/run/secrets/kubernetes.io/serviceaccount");
    String token = Files.readString(directory.resolve("token")).trim();
    String namespace = Files.readString(directory.resolve("namespace")).trim();
    var certificate =
        CertificateFactory.getInstance("X.509")
            .generateCertificate(
                new ByteArrayInputStream(Files.readAllBytes(directory.resolve("ca.crt"))));
    var trust = KeyStore.getInstance(KeyStore.getDefaultType());
    trust.load(null);
    trust.setCertificateEntry("cluster", certificate);
    var factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    factory.init(trust);
    var ssl = SSLContext.getInstance("TLS");
    ssl.init(null, factory.getTrustManagers(), null);
    var client =
        HttpClient.newBuilder().sslContext(ssl).connectTimeout(Duration.ofSeconds(3)).build();
    var uri =
        URI.create(
            "https://kubernetes.default.svc/api/v1/namespaces/"
                + namespace
                + "/pods?labelSelector="
                + URLEncoder.encode("app=" + serviceName, StandardCharsets.UTF_8));
    var response =
        client.send(
            HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 200)
      throw new IllegalStateException("Kubernetes health query unavailable");
    int ready = 0, total = 0, containers = 0, healthy = 0;
    for (var pod : json.readTree(response.body()).path("items")) {
      if (!pod.path("metadata").path("deletionTimestamp").isMissingNode()) continue;
      total++;
      for (var condition : pod.path("status").path("conditions")) {
        if (condition.path("type").asText().equals("Ready")
            && condition.path("status").asText().equals("True")) ready++;
      }
      containers += pod.path("spec").path("containers").size();
      for (var status : pod.path("status").path("containerStatuses"))
        if (status.path("ready").asBoolean()) healthy++;
    }
    return new Health(ready, total, healthy, containers);
  }
}
