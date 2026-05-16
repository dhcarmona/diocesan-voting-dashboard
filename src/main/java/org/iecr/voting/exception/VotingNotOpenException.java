package org.iecr.voting.exception;

public class VotingNotOpenException extends RuntimeException {
    public VotingNotOpenException(Long itemId) {
        super("Voting item " + itemId + " is not currently open");
    }
}
