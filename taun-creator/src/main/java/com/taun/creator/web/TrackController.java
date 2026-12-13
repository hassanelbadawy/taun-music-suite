package com.taun.creator.web;

import com.taun.creator.Track;
import com.taun.creator.TrackRepository;
import com.taun.creator.TrackStatus;
import com.taun.creator.media.AudioSniffer;
import com.taun.creator.media.UploadService;
import com.taun.creator.storage.MediaStorage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/tracks")
public class TrackController {

    private final TrackRepository tracks;
    private final UploadService uploads;
    private final MediaStorage storage;
    private final PublishingService publishing;

    public TrackController(TrackRepository tracks, UploadService uploads, MediaStorage storage,
                           PublishingService publishing) {
        this.tracks = tracks;
        this.uploads = uploads;
        this.storage = storage;
        this.publishing = publishing;
    }

    @GetMapping
    public List<TrackDto> list() {
        return tracks.findAllByOrderByCreatedAtDesc().stream().map(TrackDto::of).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TrackDto upload(@RequestParam("title") String title,
                           @RequestParam("artist") String artist,
                           @RequestParam(value = "album", required = false) String album,
                           @RequestParam(value = "genre", required = false) String genre,
                           @RequestParam(value = "releaseYear", required = false) Integer releaseYear,
                           @RequestParam(value = "publish", required = false, defaultValue = "false") boolean publish,
                           @RequestParam("file") MultipartFile file)
            throws IOException, AudioSniffer.NotAudioException {

        if (isBlank(title) || isBlank(artist)) {
            throw new IllegalArgumentException("Title and artist are required.");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose an audio file.");
        }

        Path temp = Files.createTempFile("taun-upload-", ".bin");
        try {
            file.transferTo(temp);

            // The file is checked before anything is stored or written to the database.
            AudioSniffer.SniffedAudio audio = uploads.validate(temp, file.getOriginalFilename());

            Track track = new Track();
            track.setTitle(title.trim());
            track.setArtist(artist.trim());
            track.setAlbum(trimToNull(album));
            track.setGenre(trimToNull(genre));
            track.setReleaseYear(releaseYear);
            track.setDurationMs(audio.durationMs());
            track.setOriginalFilename(file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename());
            track.setContentType(audio.contentType());
            track.setSizeBytes(Files.size(temp));
            track.setStoredFile(storage.store(temp, audio.extension()));
            track.setStatus(TrackStatus.DRAFT);
            track.setCreatedAt(Instant.now());
            track = tracks.save(track);

            if (publish) {
                track = publishing.publish(track);
            }
            return TrackDto.of(track);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @PostMapping("/{id}/publish")
    public TrackDto publish(@PathVariable long id) {
        return TrackDto.of(publishing.publish(find(id)));
    }

    @PostMapping("/{id}/unpublish")
    public TrackDto unpublish(@PathVariable long id) {
        return TrackDto.of(publishing.unpublish(find(id)));
    }

    private Track find(long id) {
        return tracks.findById(id).orElseThrow(() -> new IllegalArgumentException("No track with id " + id));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** What the browser gets. Note there is no file path here: the UI never needs one. */
    public record TrackDto(Long id, String title, String artist, String album, String genre,
                           Integer releaseYear, long durationMs, String contentType, long sizeBytes,
                           String originalFilename, String status, Instant createdAt, Instant publishedAt,
                           Long musicTrackId) {

        static TrackDto of(Track track) {
            return new TrackDto(track.getId(), track.getTitle(), track.getArtist(), track.getAlbum(),
                    track.getGenre(), track.getReleaseYear(), track.getDurationMs(), track.getContentType(),
                    track.getSizeBytes(), track.getOriginalFilename(), track.getStatus().name(),
                    track.getCreatedAt(), track.getPublishedAt(), track.getMusicTrackId());
        }
    }
}
