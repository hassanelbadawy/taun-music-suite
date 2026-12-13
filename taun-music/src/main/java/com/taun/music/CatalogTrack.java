package com.taun.music;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A published track, as TAUNMusic knows it. There is no "draft" here: drafts never arrive. */
@Entity
@Table(name = "catalog_tracks")
public class CatalogTrack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The id of the same track in TAUNCreator. Lets a re-publish update instead of duplicate. */
    @Column(name = "source_track_id", nullable = false)
    private Long sourceTrackId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 200)
    private String artist;

    @Column(length = 200)
    private String album;

    @Column(length = 80)
    private String genre;

    @Column(name = "release_year")
    private Integer releaseYear;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "content_type", nullable = false, length = 80)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    /** File name inside taun.storage.dir. Music's own copy, not Creator's. */
    @Column(name = "stored_file", nullable = false, length = 80)
    private String storedFile;

    /** Artwork file in static/img, or null. Uploading artwork is not built yet (see README). */
    @Column(name = "cover_file", length = 80)
    private String coverFile;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSourceTrackId() { return sourceTrackId; }
    public void setSourceTrackId(Long sourceTrackId) { this.sourceTrackId = sourceTrackId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getArtist() { return artist; }
    public void setArtist(String artist) { this.artist = artist; }

    public String getAlbum() { return album; }
    public void setAlbum(String album) { this.album = album; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }

    public String getStoredFile() { return storedFile; }
    public void setStoredFile(String storedFile) { this.storedFile = storedFile; }

    public String getCoverFile() { return coverFile; }
    public void setCoverFile(String coverFile) { this.coverFile = coverFile; }

    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
