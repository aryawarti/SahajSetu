package com.sahajsetu.document.storage;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;

@Component
public class MinioFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(MinioFileStorage.class);

    private final MinioClient client;
    private final String bucket;

    public MinioFileStorage(@Value("${sahajsetu.storage.endpoint}") String endpoint,
                            @Value("${sahajsetu.storage.access-key}") String accessKey,
                            @Value("${sahajsetu.storage.secret-key}") String secretKey,
                            @Value("${sahajsetu.storage.bucket}") String bucket) {
        this.client = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
        this.bucket = bucket;
    }

    @PostConstruct
    void ensureBucketExists() {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("Created vault bucket '{}'", bucket);
            }
        } catch (Exception e) {
            // Don't crash startup — uploads will fail loudly until storage is reachable.
            log.error("Could not verify vault bucket (is MinIO running?): {}", e.getMessage());
        }
    }

    @Override
    public String store(String objectKey, byte[] content, String contentType) {
        try (var stream = new ByteArrayInputStream(content)) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(stream, content.length, -1)
                    .contentType(contentType)
                    .build());
            return objectKey;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to store file in vault: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieve(String objectKey) {
        try (var stream = client.getObject(GetObjectArgs.builder()
                .bucket(bucket).object(objectKey).build())) {
            return stream.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read file from vault: " + e.getMessage(), e);
        }
    }
}
