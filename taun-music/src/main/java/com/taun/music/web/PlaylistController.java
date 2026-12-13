package com.taun.music.web;

import com.taun.music.CatalogTrack;
import com.taun.music.CatalogTrackRepository;
import com.taun.music.Playlist;
import com.taun.music.PlaylistRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/playlists")
public class PlaylistController {

    private final PlaylistRepository playlists;
    private final CatalogTrackRepository catalog;

    public PlaylistController(PlaylistRepository playlists, CatalogTrackRepository catalog) {
        this.playlists = playlists;
        this.catalog = catalog;
    }

    public record PlaylistDto(long id, String name, List<TrackDto> tracks) {
        static PlaylistDto of(Playlist playlist) {
            return new PlaylistDto(playlist.getId(), playlist.getName(),
                    playlist.getTracks().stream().map(TrackDto::of).toList());
        }
    }

    public record NewPlaylist(String name) {
    }

    @GetMapping
    public List<PlaylistDto> list() {
        return playlists.findAllByOrderByCreatedAtAsc().stream().map(PlaylistDto::of).toList();
    }

    @PostMapping
    public PlaylistDto create(@RequestBody NewPlaylist body) {
        if (body.name() == null || body.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A playlist needs a name");
        }
        Playlist playlist = new Playlist();
        playlist.setName(body.name().trim());
        playlist.setCreatedAt(Instant.now());
        return PlaylistDto.of(playlists.save(playlist));
    }

    @PostMapping("/{id}/tracks/{trackId}")
    public PlaylistDto addTrack(@PathVariable long id, @PathVariable long trackId) {
        Playlist playlist = find(id);
        CatalogTrack track = catalog.findById(trackId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No track " + trackId));

        boolean alreadyThere = playlist.getTracks().stream().anyMatch(t -> t.getId().equals(trackId));
        if (!alreadyThere) {
            playlist.getTracks().add(track);
        }
        return PlaylistDto.of(playlists.save(playlist));
    }

    @DeleteMapping("/{id}/tracks/{trackId}")
    public PlaylistDto removeTrack(@PathVariable long id, @PathVariable long trackId) {
        Playlist playlist = find(id);
        playlist.getTracks().removeIf(t -> t.getId().equals(trackId));
        return PlaylistDto.of(playlists.save(playlist));
    }

    private Playlist find(long id) {
        return playlists.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No playlist " + id));
    }
}
