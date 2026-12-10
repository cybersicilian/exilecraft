package com.cybersicilian.exile.rules.story;

/**
 * What an undertaking or ending gives, only from the pack's list: standing, titles, artifacts, coin paid from a real
 * treasury, and places. Never XP or emeralds (README rule 8); the type has no way to say them. A {@link Standing}
 * with {@code gained} false is the price of a choice.
 */
public sealed interface Reward {
    /** Standing with a house, gained or lost. */
    record Standing(Ref.HouseRef with, boolean gained) implements Reward {
    }

    /**
     * An R8 title (docs/realms.md § Titles): of a house, or Reeve of a town. {@code LEAD} is a core faction's fourth
     * rank, the one who leads it (Hand of the Crown, the Provost's voice), given only at the end of its order line.
     */
    record Title(Rank rank, Ref of) implements Reward {
        public enum Rank { FRIEND, WARDEN, CHAMPION, ENVOY, REEVE, LEAD }
    }

    /** The heirloom itself, to keep. */
    record Heirloom(Ref.ArtifactRef artifact) implements Reward {
    }

    /** Coin paid out of a town's treasury, so it is never made (R3's money rule). */
    record Coin(Ref.TownRef paidBy) implements Reward {
    }

    /** A plot granted in a land: an Outpost Deed's right to settle there. */
    record Place(Ref.LandRef land) implements Reward {
    }

    static Standing gain(Ref.HouseRef h) { return new Standing(h, true); }

    static Standing loss(Ref.HouseRef h) { return new Standing(h, false); }

    static Title title(Title.Rank r, Ref of) { return new Title(r, of); }
}
