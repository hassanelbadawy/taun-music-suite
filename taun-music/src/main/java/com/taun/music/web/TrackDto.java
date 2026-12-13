package com.taun.music.web;

import com.taun.music.CatalogTrack;

import java.time.Instant;

/** What the browser gets for a track. It carries URLs, never file paths. */
public record TrackDto(long id,
                       String title,
                       String artist,
                       String album,
                       String genre,
                       Integer releaseYear,
                       long durationMs,
                       long sizeBytes,
                       String contentType,
                       Instant publishedAt,
                       String coverUrl,
                       String streamUrl) {

    public static TrackDto of(CatalogTrack track) {
        return new TrackDto(
                track.getId(),
                track.getTitle(),
                track.getArtist(),
                track.getAlbum(),
                track.getGenre(),
                track.getReleaseYear(),
                track.getDurationMs(),
                track.getSizeBytes(),
                track.getContentType(),
                track.getPublishedAt(),
                track.getCoverFile() == null ? null : "/img/" + track.getCoverFile(),
                "/api/tracks/" + track.getId() + "/stream");
    }
}
