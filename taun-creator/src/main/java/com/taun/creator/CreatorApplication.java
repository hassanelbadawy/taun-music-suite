package com.taun.creator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * TAUNCreator: the creator side.
 *
 * Owns: the uploaded file, its metadata, and the draft/published state.
 * Does not own: the public catalogue and the streaming. That is TAUNMusic.
 */
@SpringBootApplication
public class CreatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(CreatorApplication.class, args);
    }
}
