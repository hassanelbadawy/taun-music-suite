package com.taun.music.streaming;

import com.taun.music.CatalogTrack;
import com.taun.music.CatalogTrackRepository;
import com.taun.music.storage.MediaStorage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * GET /api/tracks/{id}/stream: the one endpoint that makes seeking work.
 *
 * The three answers it can give:
 *
 *   200 OK                    no Range header: send the whole file
 *   206 Partial Content       a Range header: send only those bytes, with Content-Range
 *   416 Range Not Satisfiable the range points outside the file; say how long the file is
 *
 * The <audio> element in the browser drives this. Press play and it asks for
 * "bytes=0-", then keeps asking for more as it plays. Drag the seek bar and it
 * asks for a range near the new position, which is why seeking works without
 * downloading the whole track first.
 */
@RestController
public class StreamController {

    /** 64 KB at a time. Small enough to start fast, big enough not to hammer the disk. */
    private static final int BUFFER_SIZE = 64 * 1024;

    private final CatalogTrackRepository catalog;
    private final MediaStorage storage;
    private final RangeLog rangeLog;

    public StreamController(CatalogTrackRepository catalog, MediaStorage storage, RangeLog rangeLog) {
        this.catalog = catalog;
        this.storage = storage;
        this.rangeLog = rangeLog;
    }

    @GetMapping("/api/tracks/{id}/stream")
    public void stream(@PathVariable long id,
                       @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader,
                       HttpServletRequest request,
                       HttpServletResponse response) throws IOException {

        CatalogTrack track = catalog.findById(id).orElse(null);
        if (track == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "No track with id " + id);
            return;
        }

        Path file = storage.resolve(track.getStoredFile());
        if (!Files.exists(file)) {
            response.sendError(HttpServletResponse.SC_GONE, "The stored file is missing");
            return;
        }

        long fileLength = Files.size(file);

        // Tells the browser it may ask for pieces. Without this header a player
        // downloads the whole file and the seek bar is just decoration.
        response.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
        response.setContentType(track.getContentType());

        // No caching: it keeps the demo honest, every seek shows up in the panel.
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");

        RangeParser.ByteRange range;
        try {
            range = RangeParser.parse(rangeHeader, fileLength);
        } catch (RangeParser.UnsatisfiableRangeException e) {
            // 416 must say how long the file really is, as "bytes * / length".
            response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
            response.setHeader(HttpHeaders.CONTENT_RANGE, "bytes */" + fileLength);
            rangeLog.record(track.getId(), rangeHeader, 416, 0, e.getMessage());
            return;
        }

        if (range == null) {
            // No usable Range header: the whole file, as a normal 200.
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentLengthLong(fileLength);
            rangeLog.record(track.getId(), rangeHeader, 200, fileLength, "whole file");
            if ("HEAD".equalsIgnoreCase(request.getMethod())) {
                return;
            }
            try (InputStream in = Files.newInputStream(file)) {
                in.transferTo(response.getOutputStream());
            }
            return;
        }

        // A real partial response.
        response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
        response.setHeader(HttpHeaders.CONTENT_RANGE,
                "bytes " + range.start() + "-" + range.end() + "/" + fileLength);
        // Content-Length is the length of the RANGE, not of the file. Getting this
        // wrong is the classic bug: the player waits for bytes that never come.
        response.setContentLengthLong(range.length());
        rangeLog.record(track.getId(), rangeHeader, 206, range.length(), null);

        if ("HEAD".equalsIgnoreCase(request.getMethod())) {
            return;
        }

        // Jump straight to the first byte the client asked for, then copy exactly
        // the number of bytes we promised.
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(range.start());
            OutputStream out = response.getOutputStream();
            byte[] buffer = new byte[BUFFER_SIZE];
            long remaining = range.length();
            while (remaining > 0) {
                int want = (int) Math.min(buffer.length, remaining);
                int read = raf.read(buffer, 0, want);
                if (read < 0) {
                    break; // file shrank under us; the client will notice a short read
                }
                out.write(buffer, 0, read);
                remaining -= read;
            }
            out.flush();
        }
    }
}
