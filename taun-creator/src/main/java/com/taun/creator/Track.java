package com.taun.creator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One uploaded song, as TAUNCreator knows it. */
@Entity
@Table(name = "tracks")
public class Track {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    /** Read out of the MP3 itself at upload time, in milliseconds. 0 when we could not tell. */
    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    /** The type we sniffed from the bytes, not the one the browser guessed from the name. */
    @Column(name = "content_type", nullable = false, length = 80)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    /** File name inside taun.storage.dir. A random name, never the original one. */
    @Column(name = "stored_file", nullable = false, length = 80)
    private String storedFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TrackStatus status = TrackStatus.DRAFT;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "published_at")
    private Instant publishedAt;

    /** TAUNMusic's id for this track, once it has accepted it. Null while it is a draft. */
    @Column(name = "music_track_id")
    private Long musicTrackId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }

    public String getStoredFile() { return storedFile; }
    public void setStoredFile(String storedFile) { this.storedFile = storedFile; }

    public TrackStatus getStatus() { return status; }
    public void setStatus(TrackStatus status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }

    public Long getMusicTrackId() { return musicTrackId; }
    public void setMusicTrackId(Long musicTrackId) { this.musicTrackId = musicTrackId; }
}
