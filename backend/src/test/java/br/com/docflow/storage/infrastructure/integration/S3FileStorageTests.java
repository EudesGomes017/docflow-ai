package br.com.docflow.storage.infrastructure.integration;

import br.com.docflow.storage.application.port.out.FileStorage.FileId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class S3FileStorageTests {
    private final MemoryS3 client = new MemoryS3();
    private final S3FileStorage storage = new S3FileStorage(client, "private-files");
    private final FileId file = new FileId(UUID.randomUUID(), UUID.randomUUID());

    @Test
    @DisplayName("Cada tenant mantém seus próprios arquivos mesmo quando os identificadores coincidem")
    void scopesEachOperationToTheTenantEvenWhenObjectIdsMatch() throws IOException {
        var other = new FileId(UUID.randomUUID(), file.objectId());
        byte[] bytes = {0, 1, -1, 42};
        storage.store(file, new ByteArrayInputStream(bytes), bytes.length);
        storage.store(other, new ByteArrayInputStream(new byte[0]), 0);
        String path = "private-files/tenants/" + file.tenantId() + "/" + file.objectId();
        assertThat(client.objects.get(path)).containsExactly(bytes);

        var destination = new ByteArrayOutputStream();
        storage.retrieve(file, destination);
        assertThat(destination.toByteArray()).containsExactly(bytes);
        storage.delete(file);
        assertThat(client.objects).doesNotContainKey(path).hasSize(1);
        destination.reset();
        storage.retrieve(other, destination);
        assertThat(destination.size()).isZero();
    }

    @Test
    @DisplayName("A gravação rejeita identificadores ausentes e tamanho negativo")
    void rejectsInvalidIdentifiersAndLengthBeforeWriting() {
        assertThatNullPointerException().isThrownBy(() -> new FileId(null, file.objectId()));
        assertThatNullPointerException().isThrownBy(() -> new FileId(file.tenantId(), null));
        assertThatThrownBy(() -> storage.store(file, new ByteArrayInputStream(new byte[0]), -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(client.objects).isEmpty();
    }

    @Test
    @DisplayName("Falhas do SDK geram IOException com a causa original")
    void translatesProviderFailuresAndPreservesTheirCause() {
        client.failure = SdkClientException.create("unavailable");
        assertThatThrownBy(() -> storage.store(file, new ByteArrayInputStream(new byte[0]), 0))
                .isInstanceOf(IOException.class).hasCause(client.failure);
        assertThatThrownBy(() -> storage.retrieve(file, OutputStream.nullOutputStream()))
                .isInstanceOf(IOException.class).hasCause(client.failure);
        assertThatThrownBy(() -> storage.delete(file))
                .isInstanceOf(IOException.class).hasCause(client.failure);
    }

    private static final class MemoryS3 implements S3Client {
        private final Map<String, byte[]> objects = new HashMap<>();
        private SdkClientException failure;

        private String path(String bucket, String key) {
            if (failure != null) {
                throw failure;
            }
            return bucket + "/" + key;
        }

        @Override
        public PutObjectResponse putObject(PutObjectRequest request, RequestBody body) {
            String path = path(request.bucket(), request.key());
            try (var input = body.contentStreamProvider().newStream()) {
                byte[] bytes = input.readAllBytes();
                assertThat(body.optionalContentLength()).contains((long) bytes.length);
                objects.put(path, bytes);
                return PutObjectResponse.builder().build();
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }

        @Override
        public <T> T getObject(GetObjectRequest request, ResponseTransformer<GetObjectResponse, T> transformer) {
            byte[] bytes = objects.get(path(request.bucket(), request.key()));
            try (var input = AbortableInputStream.create(new ByteArrayInputStream(bytes))) {
                return transformer.transform(GetObjectResponse.builder().build(), input);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }

        @Override
        public DeleteObjectResponse deleteObject(DeleteObjectRequest request) {
            objects.remove(path(request.bucket(), request.key()));
            return DeleteObjectResponse.builder().build();
        }

        @Override
        public String serviceName() {
            return "s3";
        }

        @Override
        public void close() {}
    }
}
