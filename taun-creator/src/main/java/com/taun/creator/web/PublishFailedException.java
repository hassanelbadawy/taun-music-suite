package com.taun.creator.web;

/** Raised when TAUNMusic refuses or cannot take a track. The message is shown in the UI. */
public class PublishFailedException extends RuntimeException {

    public PublishFailedException(String message) {
        super(message);
    }
}
