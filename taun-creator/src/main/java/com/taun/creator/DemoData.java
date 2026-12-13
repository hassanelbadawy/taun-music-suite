package com.taun.creator;

import com.taun.creator.media.AudioSniffer;
import com.taun.creator.media.UploadService;
import com.taun.creator.storage.MediaStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/**
 * Fills an empty database so the app has something to show on the first run.
 *
 * The three "published" demo tracks carry the ids that TAUNMusic's own seed gives
 * the same three tracks (1, 2 and 3). That keeps the two screens looking consistent
 * on a fresh start. It is the only place the two databases are assumed to agree, and
 * it is demo data: a real publish always goes through the HTTP call in MusicClient.
 */
@Component
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final TrackRepository tracks;
    private final MediaStorage storage;
    private final UploadService uploads;

    public DemoData(TrackRepository tracks, MediaStorage storage, UploadService uploads) {
        this.tracks = tracks;
        this.storage = storage;
        this.uploads = uploads;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (tracks.count() > 0) {
            return;
        }

        seed("demo/maadi-el-nas.mp3", "Maadi El Nas", "Wegz", "El Ragol El Awel", "Rap", 2022, true, 1L);
        seed("demo/el-fan.mp3", "El Fan", "Amr Diab", "Tamally Maak", "Pop", 2000, true, 2L);
        seed("demo/fakarouni.mp3", "Fakarouni", "Om Kalthoum", "Enta Omri", "Tarab", 1966, true, 3L);
        seed("demo/lola-el-malama.mp3", "Lola El Malama", "Nancy Ajram", "Ah W Noss", "Pop", 2004, false, null);

        log.info("Seeded {} demo tracks", tracks.count());
    }

    private void seed(String resource, String title, String artist, String album, String genre,
                      Integer year, boolean published, Long musicTrackId) throws Exception {
        Path temp = Files.createTempFile("taun-demo-", ".mp3");
        try (InputStream in = new ClassPathResource(resource).getInputStream()) {
            Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
        }

        AudioSniffer.SniffedAudio audio = uploads.validate(temp, resource);

        Track track = new Track();
        track.setTitle(title);
        track.setArtist(artist);
        track.setAlbum(album);
        track.setGenre(genre);
        track.setReleaseYear(year);
        track.setDurationMs(audio.durationMs());
        track.setOriginalFilename(title.toLowerCase().replace(' ', '-') + ".mp3");
        track.setContentType(audio.contentType());
        track.setSizeBytes(Files.size(temp));
        track.setStoredFile(storage.store(temp, audio.extension()));
        track.setCreatedAt(Instant.now().minusSeconds(3600));
        track.setStatus(published ? TrackStatus.PUBLISHED : TrackStatus.DRAFT);
        track.setPublishedAt(published ? Instant.now().minusSeconds(1800) : null);
        track.setMusicTrackId(musicTrackId);
        tracks.save(track);

        Files.deleteIfExists(temp);
    }
}
