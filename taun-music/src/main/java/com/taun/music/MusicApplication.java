package com.taun.music;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * TAUNMusic: the listener side.
 *
 * Owns: the public catalogue, search, playlists, and the streaming endpoint
 * that answers HTTP Range requests. It never uploads anything: files arrive
 * because TAUNCreator told it where to fetch them.
 */
@SpringBootApplication
public class MusicApplication {

    public static void main(String[] args) {
        SpringApplication.run(MusicApplication.class, args);
    }
}
