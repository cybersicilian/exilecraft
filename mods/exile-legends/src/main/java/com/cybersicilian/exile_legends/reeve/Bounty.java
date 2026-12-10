package com.cybersicilian.exile_legends.reeve;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * A bounty on the reeve's board (#1177): a dangerous beast of one kind ({@code species}, an entity type id) seen near
 * the town, and {@code copper} from the town's treasury for proof of it by day {@code due}. Proof is a kill near the
 * town or the beast brought to the board alive in a jar or cage ({@link Bounties}).
 */
public final class Bounty {
    public final String id;
    public final UUID town;
    public final String species;
    public final long copper;
    public final long posted;
    public final long due;
    /** Where it was last seen, for the compass bar of a hunter with the Bounty perk; null when nobody saw where. */
    @Nullable public BlockPos seen;
    /** Characters who took it on at the board: the quest tracker follows it for them until it closes. */
    public final Set<UUID> takers = new LinkedHashSet<>();

    public Bounty(String id, UUID town, String species, long copper, long posted, long due, @Nullable BlockPos seen) {
        this.id = id;
        this.town = town;
        this.species = species;
        this.copper = copper;
        this.posted = posted;
        this.due = due;
        this.seen = seen;
    }

    public boolean expired(long day) {
        return day > due;
    }

    /** This bounty as the pack's one ask record, a hunt for one head, from {@code reeve}. */
    public com.cybersicilian.exile.rules.ask.Ask asAsk(@Nullable UUID reeve) {
        var kind = com.cybersicilian.exile.rules.ask.Ask.Kind.HUNT;
        int days = (int) Math.max(1, Math.min(Integer.MAX_VALUE, due - posted + 1));
        int stars = com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(kind, 0,
                copper, days), com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT);
        return new com.cybersicilian.exile.rules.ask.Ask(kind, id, reeve, town, species, 1, 0, Long.MAX_VALUE, stars);
    }
}
