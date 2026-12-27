package br.com.docflow;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"docflow.oidc.client-id=fixture-client", "docflow.oidc.client-secret=fixture-secret"})
@ActiveProfiles("oidc-local")
class IdentityOidcTests {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ME = "/api/v1/me";
    private static final String CALLBACK = "/api/login/oauth2/code/zitadel";
    private static final String ISSUER = "http://auth.localhost:8081";
    private static final RSAKey SIGNING_KEY = key();
    private static final RSAKey WRONG_KEY = key();
    private static final AtomicReference<Map<String, String>> REQUEST = new AtomicReference<>();
    private static final AtomicReference<String> INVALID_CLAIM = new AtomicReference<>();
    private static final AtomicBoolean TOKEN_EXCHANGED = new AtomicBoolean();

    @LocalServerPort
    private int port;

    @Test
    @DisplayName("O login usa PKCE e o logout protegido por CSRF invalida a sessão")
    void authenticatesWithPkceAndInvalidatesTheSessionOnProtectedLogout() throws Exception {
        var cookies = new CookieManager();
        var browser = HttpClient.newBuilder().cookieHandler(cookies).build();

        assertThat(get(browser, ME).statusCode()).isEqualTo(401);
        var params = begin(browser, "");
        String beforeLogin = cookies.getCookieStore().getCookies().getFirst().getValue();
        assertThat(params).containsEntry("code_challenge_method", "S256");
        assertThat(params.get("redirect_uri")).isEqualTo("http://app.localhost:8081" + CALLBACK);
        assertThat(params.get("scope").split(" ")).containsExactlyInAnyOrder("openid", "profile", "email");
        assertThat(get(browser, CALLBACK + "?code=fixture-code&state=" + params.get("state")).statusCode())
                .isEqualTo(302);
        assertThat(TOKEN_EXCHANGED.get()).isTrue();
        assertThat(cookies.getCookieStore().getCookies().getFirst().getValue()).isNotEqualTo(beforeLogin);

        var me = get(browser, ME);
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(me.body()).isEqualTo("{\"subject\":\"synthetic-subject\"}");
        assertThat(get(browser, "/api/unknown").statusCode()).isEqualTo(403);
        assertThat(get(browser, "/api/logout").statusCode()).isEqualTo(403);
        assertThat(postLogout(browser, Map.of()).statusCode()).isEqualTo(403);
        var csrf = JSON.readTree(get(browser, "/api/v1/csrf").body());
        assertThat(postLogout(browser, Map.of(csrf.get("headerName").asText(), csrf.get("token").asText()))
                .statusCode()).isEqualTo(204);
        assertThat(get(browser, ME).statusCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("O cliente rejeita um state desconhecido antes de trocar o código de autorização")
    void rejectsUnknownStateBeforeExchangingTheCode() throws Exception {
        var browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        begin(browser, "");
        assertThat(get(browser, CALLBACK + "?code=fixture-code&state=wrong").statusCode()).isEqualTo(401);
        assertThat(TOKEN_EXCHANGED.get()).isFalse();
    }

    @ParameterizedTest
    @DisplayName("O cliente rejeita tokens de identidade com assinatura ou dados inválidos")
    @ValueSource(strings = {"issuer", "audience", "expiration", "nonce", "signature"})
    void rejectsInvalidIdTokens(String claim) throws Exception {
        var browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var params = begin(browser, claim);
        assertThat(get(browser, CALLBACK + "?code=fixture-code&state=" + params.get("state")).statusCode())
                .isEqualTo(401);
        assertThat(TOKEN_EXCHANGED.get()).isTrue();
        assertThat(get(browser, ME).statusCode()).isEqualTo(401);
    }

    private Map<String, String> begin(HttpClient browser, String invalidClaim) throws Exception {
        TOKEN_EXCHANGED.set(false);
        INVALID_CLAIM.set(invalidClaim);
        var response = get(browser, "/api/oauth2/authorization/zitadel");
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Set-Cookie")).hasValueSatisfying(cookie ->
                assertThat(cookie).contains("HttpOnly", "SameSite=Lax"));
        var location = URI.create(response.headers().firstValue("Location").orElseThrow());
        assertThat(location.getHost()).isEqualTo("auth.localhost");
        var parameters = parameters(location.getRawQuery());
        assertThat(parameters.get("nonce")).isNotBlank();
        REQUEST.set(parameters);
        return parameters;
    }

    private HttpResponse<String> get(HttpClient browser, String path) throws Exception {
        return browser.send(request(path).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postLogout(HttpClient browser, Map<String, String> headers) throws Exception {
        var request = request("/api/logout").POST(HttpRequest.BodyPublishers.noBody());
        headers.forEach(request::header);
        return browser.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
    }

    private static Map<String, String> parameters(String query) {
        Map<String, String> parameters = new HashMap<>();
        Arrays.stream(query.split("&")).map(field -> field.split("=", 2)).forEach(pair ->
                parameters.put(pair[0], URLDecoder.decode(pair[1], StandardCharsets.UTF_8)));
        return parameters;
    }

    private static RSAKey key() {
        try {
            return new RSAKeyGenerator(2048).keyID("fixture-key").generate();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String idToken(String invalidClaim) throws Exception {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder()
                .issuer(invalidClaim.equals("issuer") ? "http://invalid.localhost" : ISSUER)
                .subject("synthetic-subject")
                .audience(invalidClaim.equals("audience") ? "wrong-client" : "fixture-client")
                .issueTime(Date.from(now.minusSeconds(240)))
                .expirationTime(Date.from(now.plusSeconds(invalidClaim.equals("expiration") ? -180 : 120)))
                .claim("nonce", invalidClaim.equals("nonce") ? "wrong-nonce" : REQUEST.get().get("nonce"))
                .build();
        var header = new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).keyID("fixture-key").build();
        var token = new SignedJWT(header, claims);
        token.sign(new RSASSASigner(invalidClaim.equals("signature") ? WRONG_KEY : SIGNING_KEY));
        return token.serialize();
    }

    private static void exchange(HttpExchange exchange) throws IOException {
        try {
            var form = parameters(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var hashed = MessageDigest.getInstance("SHA-256")
                    .digest(form.get("code_verifier").getBytes(StandardCharsets.US_ASCII));
            String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hashed);
            String expectedBasic = Base64.getEncoder().encodeToString(
                    "fixture-client:fixture-secret".getBytes(StandardCharsets.UTF_8));
            if (!("Basic " + expectedBasic).equals(exchange.getRequestHeaders().getFirst("Authorization"))
                    || !challenge.equals(REQUEST.get().get("code_challenge"))) {
                json(exchange, 400, "{\"error\":\"invalid_grant\"}");
                return;
            }
            TOKEN_EXCHANGED.set(true);
            json(exchange, 200, JSON.writeValueAsString(Map.of("access_token", "fixture-access",
                    "token_type", "Bearer", "expires_in", 120, "id_token", idToken(INVALID_CLAIM.get()))));
        } catch (Exception ex) {
            json(exchange, 500, "{}");
        }
    }

    private static void json(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Provider {
        private static HttpServer server;

        @Bean
        @Primary
        InMemoryClientRegistrationRepository syntheticProvider(
                org.springframework.security.oauth2.client.registration.ClientRegistrationRepository localIdentityClient) {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            server.createContext("/token", IdentityOidcTests::exchange);
            server.createContext("/keys", request ->
                    json(request, 200, JSON.writeValueAsString(Map.of("keys", new Object[]{
                            SIGNING_KEY.toPublicJWK().toJSONObject()}))));
            server.createContext("/userinfo", request -> json(request, 200, "{\"sub\":\"synthetic-subject\"}"));
            server.start();
            String origin = "http://127.0.0.1:" + server.getAddress().getPort();
            var original = localIdentityClient.findByRegistrationId("zitadel");
            return new InMemoryClientRegistrationRepository(ClientRegistration.withClientRegistration(original)
                    .tokenUri(origin + "/token").jwkSetUri(origin + "/keys").userInfoUri(origin + "/userinfo").build());
        }
    }

    @AfterAll
    static void stopProvider() {
        if (Provider.server != null) {
            Provider.server.stop(0);
        }
    }
}
