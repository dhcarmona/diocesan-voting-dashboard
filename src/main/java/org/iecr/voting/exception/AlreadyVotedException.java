package org.iecr.voting.exception;

public class AlreadyVotedException extends RuntimeException {
    public AlreadyVotedException(Long voterId, Long itemId) {
        super("Voter " + voterId + " has already voted on item " + itemId);
    }
}
