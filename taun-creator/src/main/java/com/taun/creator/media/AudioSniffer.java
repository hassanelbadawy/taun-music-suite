package com.taun.creator.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Works out what a file really is by reading its first bytes.
 *
 * Why not trust the file name? Because "song.mp3" is just text a user can type.
 * Rename a text file to .mp3 and the extension still says mp3. The bytes do not lie:
 * every audio format starts with a short, fixed signature ("magic bytes").
 *
 * The signatures we accept here:
 *
 *   "ID3"            MP3 with an ID3v2 tag in front (almost every real MP3)
 *   0xFF 0xEx/0xFx   a bare MPEG audio frame (an MP3 with no tag)
 *   "RIFF"...."WAVE" WAV
 *   "OggS"           OGG (Vorbis/Opus)
 *   "fLaC"           FLAC
 *   ...."ftyp"       MP4 container, which is what .m4a/.aac use
 *
 * Only MP3 gets a real duration here (see mp3Duration below). For the other
 * formats we store 0 and let the browser report the length when it loads the
 * file. That is a deliberate simplification, noted in the README.
 */
public final class AudioSniffer {

    /** What we decided the file is. */
    public record SniffedAudio(String contentType, String extension, long durationMs) {
    }

    /** Thrown when the bytes are not audio we can play. The message is shown to the user. */
    public static final class NotAudioException extends Exception {
        public NotAudioException(String message) {
            super(message);
        }
    }

    private AudioSniffer() {
        // static helper only
    }

    public static SniffedAudio sniff(Path file) throws IOException, NotAudioException {
        long size = Files.size(file);
        if (size < 16) {
            throw new NotAudioException("That file is too small to be audio.");
        }

        byte[] head = new byte[16];
        try (InputStream in = Files.newInputStream(file)) {
            if (in.readNBytes(head, 0, head.length) < head.length) {
                throw new NotAudioException("That file is too small to be audio.");
            }
        }
        // ISO-8859-1 maps every byte to one char, so "ID3" stays "ID3".
        String ascii = new String(head, StandardCharsets.ISO_8859_1);

        if (ascii.startsWith("ID3")) {
            return new SniffedAudio("audio/mpeg", "mp3", mp3Duration(file, size));
        }
        if (isMpegFrameSync(head[0], head[1])) {
            return new SniffedAudio("audio/mpeg", "mp3", mp3Duration(file, size));
        }
        if (ascii.startsWith("OggS")) {
            return new SniffedAudio("audio/ogg", "ogg", 0);
        }
        if (ascii.startsWith("fLaC")) {
            return new SniffedAudio("audio/flac", "flac", 0);
        }
        if (ascii.startsWith("RIFF") && ascii.substring(8, 12).equals("WAVE")) {
            return new SniffedAudio("audio/wav", "wav", 0);
        }
        if (ascii.substring(4, 8).equals("ftyp")) {
            return new SniffedAudio("audio/mp4", "m4a", 0);
        }

        throw new NotAudioException("That file is not audio we can play (MP3, WAV, OGG, FLAC or M4A).");
    }

    /** The 11 bits that start every MPEG audio frame: 1111 1111 111x xxxx. */
    private static boolean isMpegFrameSync(byte b0, byte b1) {
        return (b0 & 0xFF) == 0xFF && (b1 & 0xE0) == 0xE0;
    }

    // ---------------------------------------------------------------------
    // MP3 duration
    // ---------------------------------------------------------------------
    //
    // An MP3 is a chain of frames. Each frame starts with a 4-byte header that
    // says the bitrate and the sample rate. To get the length of the track:
    //
    //   1. skip the ID3v2 tag at the front, if there is one (its size is in bytes 6..9)
    //   2. find the first frame header
    //   3. read the bitrate and sample rate out of that header
    //   4. if the encoder wrote a Xing/Info header (variable bitrate files do),
    //      it also wrote the total frame count: frames * samplesPerFrame / sampleRate
    //      otherwise assume constant bitrate: bytes / bitrate
    //
    // We only read the first 64 KB, which is more than enough to find all of that.

    private static final int[] BITRATE_KBPS_MPEG1_L3 = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
    private static final int[] BITRATE_KBPS_MPEG2_L3 = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[] SAMPLE_RATE_MPEG1 = {44100, 48000, 32000};
    private static final int[] SAMPLE_RATE_MPEG2 = {22050, 24000, 16000};
    private static final int[] SAMPLE_RATE_MPEG25 = {11025, 12000, 8000};

    static long mp3Duration(Path file, long fileSize) throws IOException {
        byte[] data;
        try (InputStream in = Files.newInputStream(file)) {
            data = in.readNBytes((int) Math.min(fileSize, 64 * 1024));
        }

        int pos = 0;
        if (data.length > 10 && data[0] == 'I' && data[1] == 'D' && data[2] == '3') {
            // ID3v2 size is stored as four 7-bit bytes ("syncsafe"), most significant first.
            int tagSize = ((data[6] & 0x7F) << 21)
                    | ((data[7] & 0x7F) << 14)
                    | ((data[8] & 0x7F) << 7)
                    | (data[9] & 0x7F);
            pos = 10 + tagSize;
        }

        while (pos + 4 <= data.length && !isMpegFrameSync(data[pos], data[pos + 1])) {
            pos++;
        }
        if (pos + 4 > data.length) {
            return 0;
        }

        int b1 = data[pos + 1] & 0xFF;
        int b2 = data[pos + 2] & 0xFF;

        int versionBits = (b1 >> 3) & 0x03;   // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
        int layerBits = (b1 >> 1) & 0x03;     // 1 = Layer III
        int bitrateIndex = (b2 >> 4) & 0x0F;
        int sampleRateIndex = (b2 >> 2) & 0x03;

        if (bitrateIndex == 0 || bitrateIndex == 15 || sampleRateIndex == 3 || layerBits != 1) {
            return 0; // free bitrate or reserved values: not worth guessing
        }

        boolean mpeg1 = versionBits == 3;
        int[] bitrateTable = mpeg1 ? BITRATE_KBPS_MPEG1_L3 : BITRATE_KBPS_MPEG2_L3;
        int[] sampleRateTable = versionBits == 3 ? SAMPLE_RATE_MPEG1
                : versionBits == 2 ? SAMPLE_RATE_MPEG2
                : SAMPLE_RATE_MPEG25;

        int bitrateBps = bitrateTable[bitrateIndex] * 1000;
        int sampleRate = sampleRateTable[sampleRateIndex];
        int samplesPerFrame = mpeg1 ? 1152 : 576;

        long frameCount = xingFrameCount(data, pos);
        if (frameCount > 0) {
            return frameCount * samplesPerFrame * 1000L / sampleRate;
        }

        // Constant bitrate estimate. Drop the ID3v1 trailer (last 128 bytes, starts with "TAG").
        long audioBytes = fileSize - pos;
        if (audioBytes > 128 && endsWithTag(file)) {
            audioBytes -= 128;
        }
        if (audioBytes <= 0) {
            return 0;
        }
        return audioBytes * 8 * 1000L / bitrateBps;
    }

    /** Reads the frame count out of a Xing/Info header sitting in the first frame, or -1. */
    private static long xingFrameCount(byte[] data, int frameStart) {
        int limit = Math.min(data.length - 12, frameStart + 200);
        for (int i = frameStart + 4; i < limit; i++) {
            boolean xing = data[i] == 'X' && data[i + 1] == 'i' && data[i + 2] == 'n' && data[i + 3] == 'g';
            boolean info = data[i] == 'I' && data[i + 1] == 'n' && data[i + 2] == 'f' && data[i + 3] == 'o';
            if (!xing && !info) {
                continue;
            }
            int flags = readInt(data, i + 4);
            if ((flags & 0x01) == 0) {
                return -1; // the frame-count field is not present
            }
            return readInt(data, i + 8) & 0xFFFFFFFFL;
        }
        return -1;
    }

    private static int readInt(byte[] data, int at) {
        if (at + 4 > data.length) {
            return 0;
        }
        return ((data[at] & 0xFF) << 24)
                | ((data[at + 1] & 0xFF) << 16)
                | ((data[at + 2] & 0xFF) << 8)
                | (data[at + 3] & 0xFF);
    }

    private static boolean endsWithTag(Path file) {
        try (var channel = java.nio.channels.FileChannel.open(file)) {
            if (channel.size() < 128) {
                return false;
            }
            var buffer = java.nio.ByteBuffer.allocate(3);
            channel.read(buffer, channel.size() - 128);
            String tag = new String(buffer.array(), StandardCharsets.ISO_8859_1);
            return tag.equals("TAG");
        } catch (IOException e) {
            return false;
        }
    }
}
