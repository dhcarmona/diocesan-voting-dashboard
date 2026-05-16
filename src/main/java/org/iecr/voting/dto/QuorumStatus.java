package org.iecr.voting.dto;

public record QuorumStatus(long registered, long present, int quorumPct, boolean quorumReached) {

    public double presentPct() {
        if (registered == 0) return 0;
        return present * 100.0 / registered;
    }
}
