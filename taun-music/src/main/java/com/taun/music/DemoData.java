package com.taun.music;

import com.taun.music.storage.MediaStorage;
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
import java.util.List;

/**
 * Fills an empty catalogue so the app has something to play on the first run.
 *
 * These three tracks are the same three that TAUNCreator's own seed marks as
 * published, with the same ids (1, 2, 3) and the same audio clips. That way a
 * fresh pair of apps looks like a pair that has already published something.
 *
 * The durations below are the real lengths of the generated clips in
 * src/main/resources/demo. A track published through the app gets its duration
 * read out of the MP3 by TAUNCreator instead of from a constant.
 */
@Component
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final CatalogTrackRepository catalog;
    private final PlaylistRepository playlists;
    private final MediaStorage storage;

    public DemoData(CatalogTrackRepository catalog, PlaylistRepository playlists, MediaStorage storage) {
        this.catalog = catalog;
        this.playlists = playlists;
        this.storage = storage;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (catalog.count() > 0) {
            return;
        }

        CatalogTrack maadi = seed(1L, "demo/maadi-el-nas.mp3", "Maadi El Nas", "Wegz",
                "El Ragol El Awel", "Rap", 2022, 24_000, "wegz.jpg");
        CatalogTrack elFan = seed(2L, "demo/el-fan.mp3", "El Fan", "Amr Diab",
                "Tamally Maak", "Pop", 2000, 20_000, "amr-diab.jpg");
        CatalogTrack fakarouni = seed(3L, "demo/fakarouni.mp3", "Fakarouni", "Om Kalthoum",
                "Enta Omri", "Tarab", 1966, 28_000, "om-kalthoum.jpg");

        Playlist lateNight = new Playlist();
        lateNight.setName("Late night");
        lateNight.setCreatedAt(Instant.now());
        lateNight.getTracks().addAll(List.of(maadi, fakarouni));
        playlists.save(lateNight);

        log.info("Seeded {} demo tracks and 1 playlist", catalog.count());
    }

    private CatalogTrack seed(Long sourceTrackId, String resource, String title, String artist, String album,
                              String genre, Integer year, long durationMs, String cover) throws Exception {

        Path temp = Files.createTempFile("taun-demo-", ".mp3");
        try (InputStream in = new ClassPathResource(resource).getInputStream()) {
            Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
        }

        CatalogTrack track = new CatalogTrack();
        track.setSourceTrackId(sourceTrackId);
        track.setTitle(title);
        track.setArtist(artist);
        track.setAlbum(album);
        track.setGenre(genre);
        track.setReleaseYear(year);
        track.setDurationMs(durationMs);
        track.setContentType("audio/mpeg");
        track.setSizeBytes(Files.size(temp));
        track.setStoredFile(storage.store(temp, "mp3"));
        track.setCoverFile(cover);
        track.setPublishedAt(Instant.now().minusSeconds(1800));
        CatalogTrack saved = catalog.save(track);

        Files.deleteIfExists(temp);
        return saved;
    }
}
