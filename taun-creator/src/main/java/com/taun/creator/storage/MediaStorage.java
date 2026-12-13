package com.taun.creator.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Where TAUNCreator keeps the audio files it owns.
 *
 * Files are stored under a random name, never the name the user uploaded.
 * That keeps a hostile file name ("../../etc/passwd") from ever being a path,
 * and it means two people uploading "song.mp3" do not overwrite each other.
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

    /** Copies a file into storage and returns the stored name. */
    public String store(Path source, String extension) throws IOException {
        String name = UUID.randomUUID() + "." + extension;
        Files.copy(source, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    public String store(InputStream in, String extension) throws IOException {
        String name = UUID.randomUUID() + "." + extension;
        Files.copy(in, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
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
            // nothing useful to do; the file is gone from the catalogue either way
        }
    }
}
