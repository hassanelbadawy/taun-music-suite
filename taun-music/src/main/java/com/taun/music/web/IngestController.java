package com.taun.music.web;

import com.taun.music.CatalogTrack;
import com.taun.music.CatalogTrackRepository;
import com.taun.music.Playlist;
import com.taun.music.PlaylistRepository;
import com.taun.music.storage.MediaStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * The endpoint TAUNCreator calls when a track is published, and the one it calls
 * when a track goes back to draft.
 *
 * Publishing is a pull, not a push: Creator sends the metadata and a URL, and Music
 * fetches the audio itself. After this call Music owns its own copy of the file and
 * does not need Creator again.
 */
@RestController
@RequestMapping("/api/catalog")
public class IngestController {

    private static final Logger log = LoggerFactory.getLogger(IngestController.class);

    private final CatalogTrackRepository catalog;
    private final PlaylistRepository playlists;
    private final MediaStorage storage;
    private final String sharedKey;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public IngestController(CatalogTrackRepository catalog, PlaylistRepository playlists,
                            MediaStorage storage, @Value("${taun.shared-key}") String sharedKey) {
        this.catalog = catalog;
        this.playlists = playlists;
        this.storage = storage;
        this.sharedKey = sharedKey;
    }

    public record IngestRequest(Long sourceTrackId, String title, String artist, String album, String genre,
                                Integer releaseYear, long durationMs, String contentType, long sizeBytes,
                                String downloadUrl) {
    }

    public record IngestResponse(long id) {
    }

    @PostMapping("/tracks")
    public IngestResponse ingest(@RequestBody IngestRequest request,
                                 @RequestHeader(value = "X-Taun-Key", required = false) String key)
            throws IOException {

        requireKey(key);

        if (request.sourceTrackId() == null || isBlank(request.title()) || isBlank(request.artist())
                || isBlank(request.downloadUrl()) || isBlank(request.contentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "sourceTrackId, title, artist, contentType and downloadUrl are required");
        }

        Path temp = Files.createTempFile(storage.root(), "incoming-", ".bin");
        try {
            download(request.downloadUrl(), temp);
            AudioCheck.require(temp);

            // Re-publishing the same creator track updates it instead of adding a second copy.
            CatalogTrack track = catalog.findBySourceTrackId(request.sourceTrackId()).orElseGet(CatalogTrack::new);
            String previousFile = track.getStoredFile();

            track.setSourceTrackId(request.sourceTrackId());
            track.setTitle(request.title().trim());
            track.setArtist(request.artist().trim());
            track.setAlbum(trimToNull(request.album()));
            track.setGenre(trimToNull(request.genre()));
            track.setReleaseYear(request.releaseYear());
            track.setDurationMs(request.durationMs());
            track.setContentType(request.contentType());
            track.setSizeBytes(Files.size(temp));
            track.setStoredFile(storage.store(temp, extensionFor(request.contentType())));
            track.setPublishedAt(Instant.now());
            catalog.save(track);

            if (previousFile != null) {
                storage.delete(previousFile);
            }

            log.info("Ingested creator track {} as catalog track {}", request.sourceTrackId(), track.getId());
            return new IngestResponse(track.getId());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @DeleteMapping("/tracks/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @RequestHeader(value = "X-Taun-Key", required = false) String key) {
        requireKey(key);

        CatalogTrack track = catalog.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No catalog track " + id));

        // Take it out of any playlist first, or the foreign key refuses the delete.
        for (Playlist playlist : playlists.findAll()) {
            if (playlist.getTracks().removeIf(t -> t.getId().equals(id))) {
                playlists.save(playlist);
            }
        }

        catalog.delete(track);
        storage.delete(track.getStoredFile());
        log.info("Removed catalog track {} (creator track {})", id, track.getSourceTrackId());
        return ResponseEntity.noContent().build();
    }

    private void requireKey(String key) {
        if (!sharedKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing or wrong X-Taun-Key");
        }
    }

    private void download(String url, Path target) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("X-Taun-Key", sharedKey)
                    .GET()
                    .build();
            HttpResponse<Path> response = http.send(request, HttpResponse.BodyHandlers.ofFile(target));
            if (response.statusCode() != 200) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "TAUNCreator answered " + response.statusCode() + " for the file");
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not fetch the file from TAUNCreator: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The download was interrupted");
        }
    }

    /** The stored copy keeps an extension that matches its type. Streaming uses the content type. */
    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "audio/mpeg" -> "mp3";
            case "audio/wav" -> "wav";
            case "audio/ogg" -> "ogg";
            case "audio/flac" -> "flac";
            case "audio/mp4" -> "m4a";
            default -> "bin";
        };
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Small helper so the JSON body of a successful ingest is exactly {"id": n}. */
    @SuppressWarnings("unused")
    private static Map<String, Long> idBody(long id) {
        return Map.of("id", id);
    }
}
