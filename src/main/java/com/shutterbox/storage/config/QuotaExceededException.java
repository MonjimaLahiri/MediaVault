package com.shutterbox.storage.config;

/** Thrown when an upload would push a user beyond their tier limit. */
public class QuotaExceededException extends RuntimeException {
    public QuotaExceededException(String message) {
        super(message);
    }
}
