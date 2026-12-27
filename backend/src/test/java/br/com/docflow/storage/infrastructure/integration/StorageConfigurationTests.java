package br.com.docflow.storage.infrastructure.integration;

import br.com.docflow.storage.application.port.out.FileStorage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StorageConfigurationTests {
    private static final String REGION = "us-east-1";
    private static final String LOCAL = "http://minio:9000";
    private static final String SECRET = UUID.randomUUID().toString();
    private final StorageConfiguration config = new StorageConfiguration();
    private final MockEnvironment environment = new MockEnvironment();

    @Test
    @DisplayName("O armazenamento só é registrado quando o perfil storage está ativo")
    void registersStorageOnlyWithTheStorageProfile() {
        environment.setActiveProfiles("local");
        try (var context = context()) {
            assertThat(context.getBeansOfType(FileStorage.class)).isEmpty();
        }
        environment.setActiveProfiles("local", "storage");
        environment.withProperty("docflow.storage.region", REGION)
                .withProperty("docflow.storage.endpoint", LOCAL)
                .withProperty("docflow.storage.bucket", "private-files")
                .withProperty("docflow.storage.access-key", "fixture")
                .withProperty("docflow.storage.secret-key", SECRET);
        try (var context = context()) {
            assertThat(context.getBean(FileStorage.class)).isInstanceOf(S3FileStorage.class);
        }
    }

    private AnnotationConfigApplicationContext context() {
        var context = new AnnotationConfigApplicationContext();
        context.setEnvironment(environment);
        context.register(StorageConfiguration.class);
        context.refresh();
        return context;
    }

    @Test
    @DisplayName("O cliente aceita a configuração padrão da AWS e endpoints HTTPS personalizados")
    void supportsAwsDefaultsAndSecureCustomEndpointsWithoutSendingRequests() {
        environment.setActiveProfiles("prod");
        try (var aws = config.storageClient(environment, REGION, "", "", "");
             var custom = config.storageClient(environment, REGION, "https://storage.example.org", "fixture", SECRET)) {
            assertThat(aws.serviceClientConfiguration().region().id()).isEqualTo(REGION);
            assertThat(custom.serviceClientConfiguration().endpointOverride()).hasValue(java.net.URI.create("https://storage.example.org"));
            assertThatThrownBy(() -> config.fileStorage(custom, " ")).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @ParameterizedTest
    @DisplayName("A configuração rejeita endpoints inseguros ou malformados mesmo no ambiente local")
    @ValueSource(strings = {"http://storage.example.org", "ftp://minio", "relative",
            "https://user@minio", "https://minio/path", "https://minio?query", "https://minio#fragment"})
    void rejectsUnsafeEndpointsEvenLocally(String endpoint) {
        environment.setActiveProfiles("local");
        assertThatThrownBy(() -> config.storageClient(environment, REGION, endpoint, "fixture", SECRET))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("O perfil de produção bloqueia HTTP mesmo quando o perfil local também está ativo")
    void rejectsPlainHttpWhenProductionAndLocalAreBothActive() {
        environment.setActiveProfiles("prod", "local");
        assertThatThrownBy(() -> config.storageClient(environment, REGION, LOCAL, "fixture", SECRET))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("A configuração rejeita credenciais incompletas e impede o uso acidental da AWS")
    void rejectsIncompleteCredentialsAndAccidentalFallbackToAws() {
        environment.setActiveProfiles("local");
        assertThatThrownBy(() -> config.storageClient(environment, REGION, "", "", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> config.storageClient(environment, REGION, LOCAL, "fixture", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> config.storageClient(environment, REGION, LOCAL, "", SECRET))
                .isInstanceOf(IllegalArgumentException.class);
        environment.setActiveProfiles("prod");
        assertThatThrownBy(() -> config.storageClient(environment, REGION, "", "fixture", SECRET))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
