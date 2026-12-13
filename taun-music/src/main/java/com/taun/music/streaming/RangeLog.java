package com.taun.music.streaming;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Keeps the last few range requests in memory so the page can show them.
 *
 * This is a teaching aid, not part of a music service. Play a track, drag the
 * seek bar, and the panel at the bottom of TAUNMusic shows the Range header the
 * browser sent and the status we answered with. That is the whole feature, live.
 */
@Component
public class RangeLog {

    private static final int KEEP = 20;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    public record Entry(String at, long trackId, String rangeHeader, int status, long bytes, String note) {
    }

    private final Deque<Entry> entries = new ArrayDeque<>();

    public synchronized void record(long trackId, String rangeHeader, int status, long bytes, String note) {
        entries.addFirst(new Entry(TIME.format(Instant.now()), trackId,
                rangeHeader == null ? "(none)" : rangeHeader, status, bytes, note));
        while (entries.size() > KEEP) {
            entries.removeLast();
        }
    }

    public synchronized List<Entry> recent() {
        return new ArrayList<>(entries);
    }
}
