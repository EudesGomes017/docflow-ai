package br.com.docflow.storage.infrastructure.integration;

import br.com.docflow.storage.application.port.out.FileStorage;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

final class S3FileStorage implements FileStorage {
    private final S3Client client;
    private final String bucket;

    S3FileStorage(S3Client client, String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @Override
    public void store(FileId file, InputStream source, long contentLength) throws IOException {
        if (contentLength < 0) {
            throw new IllegalArgumentException("File length must be non-negative");
        }
        try {
            client.putObject(request -> request.bucket(bucket).key(key(file)),
                    RequestBody.fromInputStream(source, contentLength));
        } catch (SdkException failure) {
            throw new IOException("Could not store file", failure);
        }
    }

    @Override
    public void retrieve(FileId file, OutputStream destination) throws IOException {
        try {
            client.getObject(request -> request.bucket(bucket).key(key(file)),
                    ResponseTransformer.toOutputStream(destination));
        } catch (SdkException failure) {
            throw new IOException("Could not retrieve file", failure);
        }
    }

    @Override
    public void delete(FileId file) throws IOException {
        try {
            client.deleteObject(request -> request.bucket(bucket).key(key(file)));
        } catch (SdkException failure) {
            throw new IOException("Could not delete file", failure);
        }
    }

    private static String key(FileId file) {
        return "tenants/" + file.tenantId() + "/" + file.objectId();
    }
}
