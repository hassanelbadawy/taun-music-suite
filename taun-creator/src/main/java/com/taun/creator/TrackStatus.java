package com.taun.creator;

/**
 * The two states a track can be in on the creator side.
 *
 * DRAFT      - stored here, visible only in this app. TAUNMusic has never heard of it.
 * PUBLISHED  - TAUNMusic has its own copy of the file and lists it in the catalogue.
 */
public enum TrackStatus {
    DRAFT,
    PUBLISHED
}
