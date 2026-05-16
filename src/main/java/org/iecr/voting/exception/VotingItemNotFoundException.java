package org.iecr.voting.exception;

public class VotingItemNotFoundException extends RuntimeException {
    public VotingItemNotFoundException(Long id) {
        super("Voting item not found: " + id);
    }
}
