package org.iecr.voting.exception;

public class VoterNotFoundException extends RuntimeException {
    public VoterNotFoundException(String tokenOrCode) {
        super("Voter not found for token/code: " + tokenOrCode);
    }
}
