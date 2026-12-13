package com.taun.music.web;

import com.taun.music.CatalogTrackRepository;
import com.taun.music.streaming.RangeLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogTrackRepository catalog;
    private final RangeLog rangeLog;

    public CatalogController(CatalogTrackRepository catalog, RangeLog rangeLog) {
        this.catalog = catalog;
        this.rangeLog = rangeLog;
    }

    /** The catalogue, newest first. With ?q= it searches title, artist and album. */
    @GetMapping("/tracks")
    public List<TrackDto> tracks(@RequestParam(value = "q", required = false) String query) {
        if (query == null || query.isBlank()) {
            return catalog.findAllByOrderByPublishedAtDesc().stream().map(TrackDto::of).toList();
        }
        String term = query.trim();
        return catalog
                .findByTitleContainingIgnoreCaseOrArtistContainingIgnoreCaseOrAlbumContainingIgnoreCaseOrderByTitleAsc(
                        term, term, term)
                .stream().map(TrackDto::of).toList();
    }

    /** The last range requests, for the teaching panel in the page. */
    @GetMapping("/debug/ranges")
    public List<RangeLog.Entry> ranges() {
        return rangeLog.recent();
    }
}
