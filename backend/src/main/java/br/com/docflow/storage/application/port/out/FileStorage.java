package br.com.docflow.storage.application.port.out;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;
import java.util.UUID;

public interface FileStorage {
    record FileId(UUID tenantId, UUID objectId) {
        public FileId {
            Objects.requireNonNull(tenantId);
            Objects.requireNonNull(objectId);
        }
    }

    void store(FileId file, InputStream source, long contentLength) throws IOException;

    void retrieve(FileId file, OutputStream destination) throws IOException;

    void delete(FileId file) throws IOException;
}
