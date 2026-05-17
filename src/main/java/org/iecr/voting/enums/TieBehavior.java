package org.iecr.voting.enums;

public enum TieBehavior {
    /** A tie at the threshold automatically fails (affirmative% must strictly exceed the threshold). */
    STRICT_MAJORITY,
    /** The presiding officer casts a deciding vote to break the tie. */
    CHAIR_CASTING_VOTE,
    /** A tie triggers a mandatory re-vote. */
    FORCE_REVOTE,
    /** A tie tables the motion for a future session. */
    TABLE_MOTION
}
