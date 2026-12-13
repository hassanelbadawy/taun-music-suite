package com.taun.music.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A cheap "is this really audio?" check on the bytes Music just downloaded.
 *
 * TAUNCreator already did the full validation, including the size limit and the
 * file-name cross-check. Music only needs to know it is not about to store
 * something it cannot stream, so this looks at the first few bytes and stops.
 */
final class AudioCheck {

    private AudioCheck() {
    }

    static void require(Path file) throws IOException {
        if (Files.size(file) < 16) {
            throw new IllegalArgumentException("The file Music fetched is too small to be audio.");
        }
        byte[] head = new byte[12];
        try (InputStream in = Files.newInputStream(file)) {
            if (in.readNBytes(head, 0, head.length) < head.length) {
                throw new IllegalArgumentException("The file Music fetched is too small to be audio.");
            }
        }
        String ascii = new String(head, StandardCharsets.ISO_8859_1);
        boolean looksLikeAudio =
                ascii.startsWith("ID3")
                        || ascii.startsWith("OggS")
                        || ascii.startsWith("fLaC")
                        || (ascii.startsWith("RIFF") && ascii.substring(8, 12).equals("WAVE"))
                        || ascii.substring(4, 8).equals("ftyp")
                        || ((head[0] & 0xFF) == 0xFF && (head[1] & 0xE0) == 0xE0);
        if (!looksLikeAudio) {
            throw new IllegalArgumentException("The file Music fetched is not audio.");
        }
    }
}
