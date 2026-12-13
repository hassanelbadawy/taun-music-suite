package com.taun.creator.web;

import com.taun.creator.Track;
import com.taun.creator.TrackRepository;
import com.taun.creator.TrackStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;

/**
 * Publish and unpublish, in the one order that keeps the two apps honest.
 *
 * Publish:
 *   1. flip the row to PUBLISHED here, so the file endpoint will hand the file out
 *   2. tell Music; Music fetches the file and answers with its own id
 *   3. remember that id
 *   If step 2 fails, put the row back to DRAFT. Nothing half-published is left behind.
 *
 * Unpublish: ask Music to delete its copy first, and only then mark it draft here.
 * If Music is down, the track stays published, which is the truthful state.
 */
@Service
public class PublishingService {

    private static final Logger log = LoggerFactory.getLogger(PublishingService.class);

    private final TrackRepository tracks;
    private final MusicClient music;

    public PublishingService(TrackRepository tracks, MusicClient music) {
        this.tracks = tracks;
        this.music = music;
    }

    public Track publish(Track track) {
        if (track.getStatus() == TrackStatus.PUBLISHED) {
            return track;
        }

        track.setStatus(TrackStatus.PUBLISHED);
        track.setPublishedAt(Instant.now());
        tracks.save(track);

        try {
            long musicTrackId = music.publish(track);
            track.setMusicTrackId(musicTrackId);
            Track saved = tracks.save(track);
            log.info("Published track {} to TAUNMusic as {}", saved.getId(), musicTrackId);
            return saved;
        } catch (RuntimeException e) {
            track.setStatus(TrackStatus.DRAFT);
            track.setPublishedAt(null);
            track.setMusicTrackId(null);
            tracks.save(track);
            log.warn("Publish failed for track {}: {}", track.getId(), e.toString());
            throw new PublishFailedException("TAUNMusic did not accept the track: " + reason(e));
        }
    }

    public Track unpublish(Track track) {
        if (track.getStatus() != TrackStatus.PUBLISHED) {
            return track;
        }
        if (track.getMusicTrackId() != null) {
            music.unpublish(track.getMusicTrackId());
        }
        track.setStatus(TrackStatus.DRAFT);
        track.setPublishedAt(null);
        track.setMusicTrackId(null);
        return tracks.save(track);
    }

    /** A short, human-readable reason, without a page of stack trace. */
    private static String reason(RuntimeException e) {
        if (e instanceof RestClientResponseException httpError) {
            String body = httpError.getResponseBodyAsString();
            if (body != null && body.length() > 300) {
                body = body.substring(0, 300) + "...";
            }
            return "HTTP " + httpError.getStatusCode().value() + " " + body;
        }
        String message = e.getMessage();
        if (message == null) {
            return e.getClass().getSimpleName();
        }
        return message.length() > 300 ? message.substring(0, 300) + "..." : message;
    }
}
