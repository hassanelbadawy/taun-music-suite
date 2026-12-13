package com.taun.creator.web;

import com.taun.creator.Track;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The only way TAUNCreator talks to TAUNMusic: one HTTP call at publish time.
 *
 * We send the metadata, and a URL Music can fetch the audio from. Music does the
 * fetching, then stores its own copy. Creator never writes into Music's database
 * and never uploads into Music's folder: it just tells Music where the file is.
 */
@Service
public class MusicClient {

    private final RestClient http;
    private final String publicBaseUrl;
    private final String sharedKey;

    public MusicClient(RestClient.Builder builder,
                       @Value("${taun.music.base-url}") String musicBaseUrl,
                       @Value("${taun.creator.public-base-url}") String publicBaseUrl,
                       @Value("${taun.shared-key}") String sharedKey) {
        this.http = builder.baseUrl(musicBaseUrl).build();
        this.publicBaseUrl = publicBaseUrl;
        this.sharedKey = sharedKey;
    }

    /** Sends the track to Music and returns Music's id for it. */
    public long publish(Track track) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceTrackId", track.getId());
        body.put("title", track.getTitle());
        body.put("artist", track.getArtist());
        body.put("album", track.getAlbum());
        body.put("genre", track.getGenre());
        body.put("releaseYear", track.getReleaseYear());
        body.put("durationMs", track.getDurationMs());
        body.put("contentType", track.getContentType());
        body.put("sizeBytes", track.getSizeBytes());
        body.put("downloadUrl", publicBaseUrl + "/internal/tracks/" + track.getId() + "/file");

        IngestResponse response = http.post()
                .uri("/api/catalog/tracks")
                .header("X-Taun-Key", sharedKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(IngestResponse.class);

        if (response == null) {
            throw new IllegalStateException("TAUNMusic answered with an empty body.");
        }
        return response.id();
    }

    /** Tells Music to drop the track. Used when a published track goes back to draft. */
    public void unpublish(long musicTrackId) {
        http.delete()
                .uri("/api/catalog/tracks/{id}", musicTrackId)
                .header("X-Taun-Key", sharedKey)
                .retrieve()
                .toBodilessEntity();
    }

    record IngestResponse(long id) {
    }
}
