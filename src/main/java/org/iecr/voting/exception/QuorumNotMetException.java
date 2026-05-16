package org.iecr.voting.exception;

public class QuorumNotMetException extends RuntimeException {
    public QuorumNotMetException(long present, long required) {
        super("Quorum not met: " + present + " present, " + required + " required");
    }
}
