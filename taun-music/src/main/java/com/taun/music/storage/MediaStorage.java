package com.taun.music.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * TAUNMusic's own folder of audio files.
 *
 * Music keeps its own copy of every track. That is the point of the split: after a
 * publish, Creator can go offline and Music still streams. It also means the two
 * apps never share a file system, so each one can live on its own machine.
 */
@Component
public class MediaStorage {

    private final Path root;

    public MediaStorage(@Value("${taun.storage.dir}") String directory) throws IOException {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public Path root() {
        return root;
    }

    public String store(Path source, String extension) throws IOException {
        String name = UUID.randomUUID() + "." + extension;
        Files.copy(source, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    /** Turns a stored name back into a path, refusing anything that is not one of ours. */
    public Path resolve(String storedName) {
        if (storedName == null || !storedName.matches("[0-9a-fA-F-]{36}\\.[a-z0-9]{2,5}")) {
            throw new IllegalArgumentException("Not a stored file name: " + storedName);
        }
        Path path = root.resolve(storedName).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Path escapes the storage folder: " + storedName);
        }
        return path;
    }

    public void delete(String storedName) {
        try {
            Files.deleteIfExists(resolve(storedName));
        } catch (IOException ignored) {
            // nothing useful to do here
        }
    }
}
