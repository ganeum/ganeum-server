package com.ganeum.source.service.rawfile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface RawFileStore {

    void save(String key, Path file) throws IOException;

    List<String> findKeys(String prefix) throws IOException;

    void read(String key, Path target) throws IOException;
}
