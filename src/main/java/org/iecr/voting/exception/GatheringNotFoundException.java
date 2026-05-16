package org.iecr.voting.exception;

public class GatheringNotFoundException extends RuntimeException {
    public GatheringNotFoundException(Long id) {
        super("Gathering not found: " + id);
    }
}
