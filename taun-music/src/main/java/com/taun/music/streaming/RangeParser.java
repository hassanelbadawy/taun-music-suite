package com.taun.music.streaming;

/**
 * Turns an HTTP "Range" header into a byte range.
 *
 * ---------------------------------------------------------------------------
 * Why this exists
 * ---------------------------------------------------------------------------
 * An audio player does not download the whole song before it starts. It asks for
 * the first chunk, plays it, and when you drag the seek bar it asks for the bytes
 * around the new position. It asks with a header like:
 *
 *     Range: bytes=0-                first chunk, from 0 to the end
 *     Range: bytes=262144-524287     the bytes at minute 1-ish, if you seek there
 *     Range: bytes=-4096             just the last 4096 bytes
 *
 * The server answers with 206 Partial Content and a header saying exactly which
 * bytes it sent:
 *
 *     Content-Range: bytes 262144-524287/4194304
 *
 * Get that wrong (send 200 with the whole file, or the wrong offsets) and seeking
 * breaks: the player jumps to the wrong place, or refuses to play at all.
 *
 * ---------------------------------------------------------------------------
 * What this class supports
 * ---------------------------------------------------------------------------
 * One range only. A multi-range request ("bytes=0-99,200-299") is legal HTTP but
 * almost nothing sends it, and answering it means building a multipart body.
 * When we see one we return null, and the controller sends the whole file with a
 * 200, which is always a valid answer.
 *
 * Anything we cannot parse also returns null (whole file). Only a range that is
 * well formed but points outside the file is an error: that throws, and the
 * controller answers 416.
 */
public final class RangeParser {

    /** A range that cannot be served, e.g. it starts after the end of the file. Becomes a 416. */
    public static final class UnsatisfiableRangeException extends Exception {
        public UnsatisfiableRangeException(String message) {
            super(message);
        }
    }

    /** Inclusive byte positions. start and end are both inside the file. */
    public record ByteRange(long start, long end) {

        /** How many bytes this range covers. */
        public long length() {
            return end - start + 1;
        }
    }

    private RangeParser() {
        // static helper only
    }

    /**
     * @param header     the raw Range header, or null when the client sent none
     * @param fileLength size of the file in bytes
     * @return the range to serve, or null to mean "send the whole file with a 200"
     * @throws UnsatisfiableRangeException when the range is valid syntax but cannot be served
     */
    public static ByteRange parse(String header, long fileLength) throws UnsatisfiableRangeException {

        // No header: the client wants the whole file.
        if (header == null || header.isBlank()) {
            return null;
        }

        String value = header.trim();

        // Only byte ranges make sense for a file. Anything else: whole file.
        if (!value.regionMatches(true, 0, "bytes=", 0, 6)) {
            return null;
        }

        String spec = value.substring(6).trim();

        // More than one range: we do not build multipart responses. Whole file.
        if (spec.contains(",")) {
            return null;
        }

        int dash = spec.indexOf('-');
        if (dash < 0) {
            return null;
        }

        String first = spec.substring(0, dash).trim();
        String last = spec.substring(dash + 1).trim();

        long start;
        long end;

        if (first.isEmpty()) {
            // "bytes=-500": the LAST 500 bytes. Not "from -500".
            long suffixLength;
            try {
                suffixLength = Long.parseLong(last);
            } catch (NumberFormatException e) {
                return null;
            }
            if (suffixLength <= 0) {
                throw new UnsatisfiableRangeException("A suffix range must be longer than 0 bytes");
            }
            start = Math.max(0, fileLength - suffixLength);
            end = fileLength - 1;

        } else {
            try {
                start = Long.parseLong(first);
            } catch (NumberFormatException e) {
                return null;
            }
            if (start < 0) {
                throw new UnsatisfiableRangeException("A range cannot start before byte 0");
            }

            if (last.isEmpty()) {
                // "bytes=1000-": from 1000 to the end.
                end = fileLength - 1;
            } else {
                try {
                    end = Long.parseLong(last);
                } catch (NumberFormatException e) {
                    return null;
                }
            }

            if (end < start) {
                throw new UnsatisfiableRangeException("The range ends before it starts");
            }
            // Clients often ask for more than the file has ("bytes=0-999999999").
            // The spec says clamp, not fail.
            if (end >= fileLength) {
                end = fileLength - 1;
            }
        }

        if (fileLength <= 0 || start >= fileLength) {
            throw new UnsatisfiableRangeException("The range starts after the end of the file");
        }

        return new ByteRange(start, end);
    }
}
