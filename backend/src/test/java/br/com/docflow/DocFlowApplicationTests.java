package br.com.docflow;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DocFlowApplicationTests {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    private int port;

    @ParameterizedTest
    @DisplayName("Os endpoints de saúde retornam o estado sem expor detalhes internos")
    @CsvSource(delimiter = '|', textBlock = """
            /actuator/health           | {"status":"UP","groups":["liveness","readiness"]}
            /actuator/health/liveness  | {"status":"UP"}
            /actuator/health/readiness | {"status":"UP"}
            """)
    void reportsHealthWithoutInternalDetails(String path, String expectedBody) throws Exception {
        var response = get(path);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body())).isEqualTo(JSON.readTree(expectedBody));
    }

    @ParameterizedTest
    @DisplayName("As rotas protegidas retornam 403 quando o OIDC está desativado")
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/health/diskSpace",
            "/api/v1/me", "/login", "/logout"})
    void deniesOtherRoutes(String path) throws Exception {
        var response = get(path);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
    }

    private HttpResponse<String> get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
