package br.com.docflow.storage.infrastructure.integration;

import br.com.docflow.storage.application.port.out.FileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
@Profile("storage")
class StorageConfiguration {
    @Bean(destroyMethod = "close")
    S3Client storageClient(Environment environment,
                           @Value("${docflow.storage.region}") String region,
                           @Value("${docflow.storage.endpoint:}") String endpoint,
                           @Value("${docflow.storage.access-key:}") String accessKey,
                           @Value("${docflow.storage.secret-key:}") String secretKey) {
        var builder = S3Client.builder().region(Region.of(region));
        if (endpoint.isBlank()) {
            if (environment.matchesProfiles("local") || !accessKey.isBlank() || !secretKey.isBlank()) {
                throw new IllegalArgumentException("An explicit storage endpoint is required");
            }
            return builder.build();
        }
        if (accessKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalArgumentException("Storage requires both access and secret keys");
        }
        URI uri = URI.create(endpoint);
        requireSecureEndpoint(uri, environment.matchesProfiles("local & !prod"));
        return builder.endpointOverride(uri)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }

    private static void requireSecureEndpoint(URI uri, boolean local) {
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || !uri.getPath().isEmpty()) {
            throw new IllegalArgumentException("Invalid storage endpoint");
        }
        boolean localHttp = local && "http".equals(uri.getScheme())
                && Set.of("minio", "localhost", "127.0.0.1").contains(uri.getHost());
        if (!localHttp && !"https".equals(uri.getScheme())) {
            throw new IllegalArgumentException("Storage requires HTTPS outside local development");
        }
    }

    @Bean
    FileStorage fileStorage(S3Client storageClient, @Value("${docflow.storage.bucket}") String bucket) {
        if (bucket.isBlank()) {
            throw new IllegalArgumentException("Storage bucket is required");
        }
        return new S3FileStorage(storageClient, bucket);
    }
}
