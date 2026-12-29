package com.ganeum.source.service.rawfile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

@Component
@ConditionalOnProperty(name = "ganeum.raw-file-store.type", havingValue = "s3")
class S3RawFileStore implements RawFileStore {

    private final String bucket;
    private final S3Client s3Client;

    S3RawFileStore(
            @Value("${ganeum.raw-file-store.bucket}") String bucket,
            @Value("${ganeum.raw-file-store.region}") String region) {
        this.bucket = bucket;
        this.s3Client = S3Client.builder()
                .region(Region.of(region))
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }

    @Override
    public void save(String key, Path file) {
        s3Client.putObject(request -> request.bucket(bucket).key(key), file);
    }

    @Override
    public List<String> findKeys(String prefix) {
        return s3Client.listObjectsV2Paginator(request -> request.bucket(bucket).prefix(prefix)).contents().stream()
                .map(S3Object::key)
                .toList();
    }

    @Override
    public void read(String key, Path target) throws IOException {
        try (InputStream content =
                s3Client.getObject(request -> request.bucket(bucket).key(key))) {
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
