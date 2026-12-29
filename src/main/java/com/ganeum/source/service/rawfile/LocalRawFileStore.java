package com.ganeum.source.service.rawfile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ganeum.raw-file-store.type", havingValue = "local")
class LocalRawFileStore implements RawFileStore {

    private final Path directory;

    LocalRawFileStore(@Value("${ganeum.raw-file-store.directory}") Path directory) {
        this.directory = directory;
    }

    @Override
    public void save(String key, Path file) throws IOException {
        Path target = directory.resolve(key);
        Files.createDirectories(target.getParent());
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public List<String> findKeys(String prefix) throws IOException {
        if (!Files.exists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> directory.relativize(file).toString())
                    .filter(key -> key.startsWith(prefix))
                    .toList();
        }
    }

    @Override
    public void read(String key, Path target) throws IOException {
        Files.copy(directory.resolve(key), target, StandardCopyOption.REPLACE_EXISTING);
    }
}
