package com.slotly.common;

/**
 * Thrown when an operation violates a uniqueness or state conflict (mapped to HTTP 409).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
