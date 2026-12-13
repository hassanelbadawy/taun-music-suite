package com.taun.creator.web;

import com.taun.creator.Track;
import com.taun.creator.TrackRepository;
import com.taun.creator.TrackStatus;
import com.taun.creator.storage.MediaStorage;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The door TAUNMusic knocks on to pick up a file. Not part of the public UI.
 *
 * Three rules:
 *   - the caller must present the shared key
 *   - the track must be published (a draft is never handed out)
 *   - only the stored file for that track id is served, never a path from the request
 */
@RestController
public class InternalFileController {

    private final TrackRepository tracks;
    private final MediaStorage storage;
    private final String sharedKey;

    public InternalFileController(TrackRepository tracks, MediaStorage storage,
                                  @Value("${taun.shared-key}") String sharedKey) {
        this.tracks = tracks;
        this.storage = storage;
        this.sharedKey = sharedKey;
    }

    @GetMapping("/internal/tracks/{id}/file")
    public void file(@PathVariable long id,
                     @RequestHeader(value = "X-Taun-Key", required = false) String headerKey,
                     @RequestParam(value = "key", required = false) String queryKey,
                     HttpServletResponse response) throws IOException {

        String presented = headerKey != null ? headerKey : queryKey;
        if (!sharedKey.equals(presented)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Missing or wrong X-Taun-Key");
            return;
        }

        Track track = tracks.findById(id).orElse(null);
        if (track == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "No track with id " + id);
            return;
        }
        if (track.getStatus() != TrackStatus.PUBLISHED) {
            response.sendError(HttpServletResponse.SC_CONFLICT, "That track is a draft");
            return;
        }

        Path file = storage.resolve(track.getStoredFile());
        if (!Files.exists(file)) {
            response.sendError(HttpServletResponse.SC_GONE, "The stored file is missing");
            return;
        }

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(track.getContentType());
        response.setContentLengthLong(Files.size(file));
        try (InputStream in = Files.newInputStream(file)) {
            in.transferTo(response.getOutputStream());
        }
    }
}
