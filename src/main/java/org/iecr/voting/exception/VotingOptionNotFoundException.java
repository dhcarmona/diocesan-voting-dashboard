package org.iecr.voting.exception;

public class VotingOptionNotFoundException extends RuntimeException {
    public VotingOptionNotFoundException(Long id) {
        super("Voting option not found: " + id);
    }
}
