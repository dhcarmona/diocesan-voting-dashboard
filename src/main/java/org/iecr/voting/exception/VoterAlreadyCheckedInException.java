package org.iecr.voting.exception;

public class VoterAlreadyCheckedInException extends RuntimeException {
    public VoterAlreadyCheckedInException(Long voterId) {
        super("Voter " + voterId + " is already checked in");
    }
}
