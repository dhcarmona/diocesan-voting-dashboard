package org.iecr.voting.enums;

public enum ApprovalDenominator {
    /** Threshold is calculated against the number of votes actually cast. */
    VOTES_CAST,
    /** Threshold is calculated against the number of members currently present.
     *  Members who do not vote count against the resolution. */
    MEMBERS_PRESENT
}
