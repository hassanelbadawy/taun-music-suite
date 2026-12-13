package com.taun.creator.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The name-vs-content rule, which is the point of validating by content. */
class UploadServiceTest {

    @TempDir
    Path temp;

    private final UploadService uploads = new UploadService();

    private Path mp3() throws Exception {
        Path file = temp.resolve("real-audio");
        byte[] bytes = new byte[128];
        bytes[0] = 'I';
        bytes[1] = 'D';
        bytes[2] = '3';
        Files.write(file, bytes);
        return file;
    }

    @Test
    void mp3NamedAsMp3IsAccepted() throws Exception {
        assertEquals("audio/mpeg", uploads.validate(mp3(), "song.mp3").contentType());
    }

    @Test
    void mp3NamedAsTextIsRefused() throws Exception {
        assertThrows(AudioSniffer.NotAudioException.class, () -> uploads.validate(mp3(), "song.txt"));
    }

    @Test
    void textNamedAsMp3IsRefused() throws Exception {
        Path fake = temp.resolve("fake");
        Files.writeString(fake, "definitely not audio, just words in a file");
        assertThrows(AudioSniffer.NotAudioException.class, () -> uploads.validate(fake, "song.mp3"));
    }

    @Test
    void nameWithoutExtensionIsAccepted() throws Exception {
        assertEquals("audio/mpeg", uploads.validate(mp3(), "song").contentType());
    }
}
