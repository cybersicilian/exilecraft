package com.cybersicilian.exile_legends.raids;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * A raid band's leader and what it remembers (Living world tab, idea 6). A leader who escapes keeps a tally of how
 * its band died, learns one trick from the worst of it, and goes to ground at a lair until it leads again. No
 * Minecraft types.
 */
public final class RaidLeader {
    public enum Status { RAIDING, ESCAPED, DEAD }

    public final UUID id;
    public final String name;
    /** The town it raids. */
    public final UUID town;
    public final String townName;
    public Status status = Status.RAIDING;
    public Trick trick = Trick.NONE;
    public int raidsLed;
    /** The {@link RaidForce} its band comes from, by id; empty for the generic band. It keeps it when it returns. */
    public String force = "";
    /** Lair position (block x/z) once it has escaped; meaningless before. */
    public int lairX, lairZ;
    public record Sighting(String dimension, int x, int y, int z, long day) {}
    public Sighting lastSeen;
    public final Map<UUID, Sighting> reports = new java.util.HashMap<>();

    public boolean seen(Sighting at, UUID town) {
        boolean changed = !at.equals(lastSeen);
        lastSeen = at;
        if (town != null) changed |= !at.equals(reports.put(town, at));
        return changed;
    }
    public boolean hasLair;
    /** The camp has been built and the leader placed there (it then lives in the lair's chunk). */
    public boolean lairBuilt;
    /** Dread Name cleared this camp. Its stores stay and its guards must not reload. */
    public boolean deserted;
    /** How the band of its last raid died. */
    public final Map<DeathCause, Integer> losses = new EnumMap<>(DeathCause.class);

    public RaidLeader(UUID id, String name, UUID town, String townName) {
        this.id = id;
        this.name = name;
        this.town = town;
        this.townName = townName;
    }

    public void lost(DeathCause cause) {
        losses.merge(cause, 1, Integer::sum);
    }

    /** The cause that killed most of the band; ties go to the first in {@link DeathCause} order. OTHER if none. */
    public DeathCause worstLoss() {
        return DeathCause.worst(losses);
    }

    /**
     * It got away: it learns from its losses (a band that never reached anyone learns to dig, as sappers) and makes
     * camp at the given lair.
     */
    public void escape(int lairX, int lairZ) {
        trick = worstLoss().lesson();
        losses.clear();
        status = Status.ESCAPED;
        this.lairX = lairX;
        this.lairZ = lairZ;
        hasLair = true;
        lairBuilt = false;
        deserted = false;
    }

    /** It leads again: back on the road to its town, with the camp left behind. */
    public void ride() {
        status = Status.RAIDING;
        raidsLed++;
        lairBuilt = false;
        deserted = false;
    }

    public void die() {
        status = Status.DEAD;
    }
}
