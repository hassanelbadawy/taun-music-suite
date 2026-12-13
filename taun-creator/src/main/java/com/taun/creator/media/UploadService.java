package com.taun.creator.media;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The rules an upload has to pass before we store it.
 *
 * Two checks matter:
 *   1. the bytes must really be audio (AudioSniffer)
 *   2. the name must not contradict the bytes, and the file must be under the limit
 *
 * The second rule is what "validate by content, not by extension" means in practice:
 * a text file renamed to .mp3 fails rule 1, and an MP3 renamed to .txt fails rule 2.
 */
@Service
public class UploadService {

    public static final long MAX_BYTES = 20L * 1024 * 1024;

    /** Which file extensions we accept for each type we can actually sniff. */
    private static final Map<String, Set<String>> ALLOWED_EXTENSIONS = Map.of(
            "audio/mpeg", Set.of("mp3", "mp2", "mpga"),
            "audio/wav", Set.of("wav"),
            "audio/ogg", Set.of("ogg", "oga"),
            "audio/flac", Set.of("flac"),
            "audio/mp4", Set.of("m4a", "mp4", "aac")
    );

    public AudioSniffer.SniffedAudio validate(Path file, String originalFilename)
            throws AudioSniffer.NotAudioException, IOException {

        long size = Files.size(file);
        if (size == 0) {
            throw new AudioSniffer.NotAudioException("That file is empty.");
        }
        if (size > MAX_BYTES) {
            throw new AudioSniffer.NotAudioException(
                    "That file is " + megabytes(size) + " MB. The limit is " + megabytes(MAX_BYTES) + " MB.");
        }

        AudioSniffer.SniffedAudio audio = AudioSniffer.sniff(file);

        String extension = extensionOf(originalFilename);
        if (!extension.isEmpty()) {
            Set<String> allowed = ALLOWED_EXTENSIONS.getOrDefault(audio.contentType(), Set.of());
            if (!allowed.contains(extension)) {
                throw new AudioSniffer.NotAudioException("The file is named ." + extension
                        + " but its content is " + audio.contentType()
                        + ". Rename it to ." + audio.extension() + " and upload again.");
            }
        }
        return audio;
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f", bytes / (1024.0 * 1024.0));
    }
}
