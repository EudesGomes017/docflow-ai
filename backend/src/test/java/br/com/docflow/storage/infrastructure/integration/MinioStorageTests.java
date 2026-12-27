package br.com.docflow.storage.infrastructure.integration;

import br.com.docflow.storage.application.port.out.FileStorage;
import br.com.docflow.storage.application.port.out.FileStorage.FileId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.mock.env.MockEnvironment;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "DOCFLOW_TEST_MINIO", matches = "true")
class MinioStorageTests {

    private final FileId file = new FileId(UUID.randomUUID(), UUID.randomUUID());
    private S3Client client;
    private FileStorage storage;
    private String bucket;
    private String endpoint;

    @BeforeEach
    void connectToLocalMinio() {
        var env = System.getenv();
        int port = Integer.parseInt(env.getOrDefault("DOCFLOW_MINIO_PORT", "9000"));
        endpoint = "http://127.0.0.1:" + port;
        bucket = env.getOrDefault("DOCFLOW_STORAGE_BUCKET", "docflow-private");

        var local = new MockEnvironment();
        local.setActiveProfiles("local");
        var config = new StorageConfiguration();
        client = config.storageClient(
                local,
                env.getOrDefault("DOCFLOW_STORAGE_REGION", "us-east-1"),
                endpoint,
                env.getOrDefault("DOCFLOW_STORAGE_ACCESS_KEY", ""),
                env.getOrDefault("DOCFLOW_STORAGE_SECRET_KEY", ""));
        storage = config.fileStorage(client, bucket);
    }

    @AfterEach
    void closeClient() {
        if (client != null) {
            client.close();
        }
    }

    @Test
    @DisplayName("O backend pode gravar, ler e excluir arquivos privados, sem listar o bucket nem permitir leitura anônima")
    void storesPrivateObjectsAndDeniesAnonymousReadsAndBucketListing() throws Exception {
        byte[] bytes = {0, 1, -1, 42};
        storage.store(file, new ByteArrayInputStream(bytes), bytes.length);
        try {
            var destination = new ByteArrayOutputStream();
            storage.retrieve(file, destination);
            assertThat(destination.toByteArray()).containsExactly(bytes);

            assertAnonymousReadDenied();
            assertBucketListingDenied();
        } finally {
            storage.delete(file);
        }

        assertThatThrownBy(() -> storage.retrieve(file, new ByteArrayOutputStream()))
                .isInstanceOf(IOException.class)
                .hasCauseInstanceOf(S3Exception.class);
    }

    private void assertAnonymousReadDenied() throws IOException, InterruptedException {
        var uri = URI.create("%s/%s/tenants/%s/%s".formatted(endpoint, bucket, file.tenantId(), file.objectId()));
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build();
        try (var anonymous = HttpClient.newHttpClient()) {
            var response = anonymous.send(request, HttpResponse.BodyHandlers.discarding());
            assertThat(response.statusCode()).isEqualTo(403);
        }
    }

    private void assertBucketListingDenied() {
        assertThatThrownBy(() -> client.listObjectsV2(request -> request.bucket(bucket)))
                .isInstanceOfSatisfying(S3Exception.class, error -> assertThat(error.statusCode()).isEqualTo(403));
    }
}
