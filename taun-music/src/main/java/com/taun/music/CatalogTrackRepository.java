package com.taun.music;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CatalogTrackRepository extends JpaRepository<CatalogTrack, Long> {

    List<CatalogTrack> findAllByOrderByPublishedAtDesc();

    Optional<CatalogTrack> findBySourceTrackId(Long sourceTrackId);

    /** Search across the three fields a listener would type into the box. */
    List<CatalogTrack> findByTitleContainingIgnoreCaseOrArtistContainingIgnoreCaseOrAlbumContainingIgnoreCaseOrderByTitleAsc(
            String title, String artist, String album);
}
