package com.taun.creator.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What the sniffer must accept and must refuse. Run with: mvn test */
class AudioSnifferTest {

    @TempDir
    Path temp;

    @Test
    void textFileRenamedToMp3IsRefused() throws Exception {
        Path fake = temp.resolve("song.mp3");
        Files.writeString(fake, "this is not audio, it is just text pretending to be a song");

        assertThrows(AudioSniffer.NotAudioException.class, () -> AudioSniffer.sniff(fake));
    }

    @Test
    void id3HeaderIsMp3() throws Exception {
        Path file = temp.resolve("tagged.bin");
        byte[] bytes = new byte[64];
        bytes[0] = 'I';
        bytes[1] = 'D';
        bytes[2] = '3';
        Files.write(file, bytes);

        AudioSniffer.SniffedAudio audio = AudioSniffer.sniff(file);
        assertEquals("audio/mpeg", audio.contentType());
        assertEquals("mp3", audio.extension());
    }

    @Test
    void wavHeaderIsWav() throws Exception {
        Path file = temp.resolve("clip.bin");
        byte[] bytes = new byte[64];
        System.arraycopy("RIFF".getBytes(), 0, bytes, 0, 4);
        System.arraycopy("WAVE".getBytes(), 0, bytes, 8, 4);
        Files.write(file, bytes);

        assertEquals("audio/wav", AudioSniffer.sniff(file).contentType());
    }

    @Test
    void tinyFileIsRefused() throws Exception {
        Path file = temp.resolve("tiny.mp3");
        Files.write(file, new byte[]{1, 2, 3});

        assertThrows(AudioSniffer.NotAudioException.class, () -> AudioSniffer.sniff(file));
    }
}
