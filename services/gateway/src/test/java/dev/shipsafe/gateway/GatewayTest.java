package dev.shipsafe.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** The gateway in front of a fake core-service, on a real port. Rate limit tests use the real Redis. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "shipsafe.rate-limit.api.replenish-rate=1", "shipsafe.rate-limit.api.burst=2",
        "shipsafe.rate-limit.sdk.replenish-rate=1", "shipsafe.rate-limit.sdk.burst=2"})
@AutoConfigureWebTestClient
class GatewayTest {

    static final StubBackend BACKEND = new StubBackend();

    @DynamicPropertySource
    static void backendUrl(DynamicPropertyRegistry registry) {
        registry.add("shipsafe.core-url", () -> "http://127.0.0.1:" + BACKEND.port());
    }

    @Autowired
    WebTestClient client;
    @Value("${shipsafe.jwt.secret}")
    String secret;

    int hitsBefore;

    @BeforeEach
    void rememberHits() {
        hitsBefore = BACKEND.hits.get();
    }

    // ---- JWT check

    @Test
    void protectedPathWithoutTokenIs401AndNeverReachesCoreService() {
        client.get().uri("/v1/orgs").exchange().expectStatus().isUnauthorized();

        assertEquals(hitsBefore, BACKEND.hits.get());
    }

    @Test
    void wrongSignatureAndExpiredTokensAreRejectedAtTheGateway() {
        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(token("u1", secret + "-other", Instant.now().plusSeconds(600))))
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(token("u1", secret, Instant.now().minusSeconds(600))))
                .exchange().expectStatus().isUnauthorized();

        assertEquals(hitsBefore, BACKEND.hits.get());
    }

    @Test
    void validTokenIsForwardedToCoreServiceWithItsAuthorizationHeader() {
        String token = token(newUser(), secret, Instant.now().plusSeconds(600));

        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(token)).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.path").isEqualTo("/v1/orgs")
                .jsonPath("$.authorization").isEqualTo("Bearer " + token);
    }

    @Test
    void loginSdkAndHealthPathsNeedNoJwt() {
        client.post().uri("/v1/auth/otp/request").exchange().expectStatus().isOk();
        client.get().uri("/v1/sdk/config").header("X-API-Key", "ss_" + UUID.randomUUID()).exchange().expectStatus().isOk();
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    // ---- trace id

    @Test
    void everyResponseGetsATraceIdAndCoreServiceReceivesTheSameOne() {
        String traceId = client.get().uri("/v1/auth/ping").exchange().expectStatus().isOk()
                .expectHeader().exists("X-Trace-Id")
                .returnResult(String.class).getResponseHeaders().getFirst("X-Trace-Id");

        client.get().uri("/v1/auth/ping").header("X-Trace-Id", "abc-12345678").exchange()
                .expectHeader().valueEquals("X-Trace-Id", "abc-12345678") // a sane id from the caller is kept
                .expectBody().jsonPath("$.traceId").isEqualTo("abc-12345678");
        assertNotEquals("", traceId);
    }

    @Test
    void anUnsafeTraceIdIsReplaced_andRejectedRequestsAlsoCarryOne() {
        client.get().uri("/v1/auth/ping").header("X-Trace-Id", "bad id with spaces").exchange()
                .expectHeader().value("X-Trace-Id", id -> assertTrue(id.matches("[0-9a-f-]{36}"), id));

        client.get().uri("/v1/orgs").exchange().expectStatus().isUnauthorized().expectHeader().exists("X-Trace-Id");
    }

    // ---- CORS

    @Test
    void browserPreflightFromTheDashboardIsAnsweredWithoutAToken() {
        client.options().uri("/v1/orgs")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:5173")
                .expectHeader().valueEquals("Access-Control-Allow-Credentials", "true");

        client.options().uri("/v1/orgs")
                .header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "POST")
                .exchange().expectStatus().isForbidden();
        assertEquals(hitsBefore, BACKEND.hits.get());
    }

    @Test
    void etagIsExposedToTheBrowserSdk() {
        client.get().uri("/v1/sdk/config").header("Origin", "http://localhost:5174").header("X-API-Key", "ss_" + UUID.randomUUID())
                .exchange().expectHeader().valueEquals("Access-Control-Expose-Headers", "ETag, X-Trace-Id");
    }

    // ---- rate limit (limits are 1 per second, burst 2, for this test class)

    @Test
    void thirdQuickRequestOfTheSameUserGets429_butAnotherUserIsNotAffected() {
        String alice = token(newUser(), secret, Instant.now().plusSeconds(600));
        String bob = token(newUser(), secret, Instant.now().plusSeconds(600));

        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(alice)).exchange()
                .expectStatus().isOk().expectHeader().exists("X-RateLimit-Remaining");
        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(alice)).exchange().expectStatus().isOk();
        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(alice)).exchange().expectStatus().isEqualTo(429);

        client.get().uri("/v1/orgs").headers(h -> h.setBearerAuth(bob)).exchange().expectStatus().isOk();
    }

    @Test
    void sdkLimitIsPerApiKey() {
        String keyA = "ss_" + UUID.randomUUID();
        String keyB = "ss_" + UUID.randomUUID();

        client.get().uri("/v1/sdk/config").header("X-API-Key", keyA).exchange().expectStatus().isOk();
        client.get().uri("/v1/sdk/config").header("X-API-Key", keyA).exchange().expectStatus().isOk();
        client.get().uri("/v1/sdk/config").header("X-API-Key", keyA).exchange().expectStatus().isEqualTo(429);
        client.get().uri("/v1/sdk/config").header("X-API-Key", keyB).exchange().expectStatus().isOk();
    }

    // ---- SSE

    @Test
    void liveStreamIsPassedThroughEventByEventWithoutBuffering() {
        List<Long> arrivalMs = new CopyOnWriteArrayList<>();
        long start = System.nanoTime();

        client.mutate().responseTimeout(Duration.ofSeconds(10)).build()
                .get().uri("/v1/sdk/stream?apiKey=ss_" + UUID.randomUUID()).accept(MediaType.TEXT_EVENT_STREAM)
                .exchange().expectStatus().isOk()
                .returnResult(String.class).getResponseBody()
                .doOnNext(event -> arrivalMs.add((System.nanoTime() - start) / 1_000_000))
                .take(2).blockLast(Duration.ofSeconds(10));

        assertEquals(2, arrivalMs.size());
        assertTrue(arrivalMs.get(0) < 500, "first event should arrive at once, arrived after " + arrivalMs.get(0) + " ms");
        assertTrue(arrivalMs.get(1) - arrivalMs.get(0) >= 500, "events were delivered together: " + arrivalMs);
    }

    private static String newUser() {
        return String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits()));
    }

    private static String token(String subject, String signingSecret, Instant expires) {
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(signingSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(subject).issuedAt(expires.minusSeconds(900)).expiresAt(expires).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
