package com.cybersicilian.exile_legends.dead;

import com.cybersicilian.exile_commons.town.Needs;
import java.util.Collection;
import java.util.UUID;

/**
 * The rules of the dead (Living world, idea 4). Buried within {@link #GRACE_DAYS}, a death is grieved and let
 * go. Left unburied past it, the dead are restless: a shade walks the town at night, and the town feels it in its
 * sense of safety until someone lays them to rest. Pure Java.
 */
public final class DeadRules {
    public static final int GRACE_DAYS = 3;
    /** Mood lost by everyone in a town where a shade walks: the safety need's weight times 40 points of safety. */
    public static final double SHADE_PENALTY = 40 * Needs.W_SAFETY;
    /** Blocks around a coffin searched for its headstone (and around a headstone for its coffin). */
    public static final int GRAVE_REACH = 2;

    private DeadRules() {}

    /** Buried on time if laid to rest within the grace days. */
    public static boolean onTime(Departed d, long day) {
        return day - d.bodyDay() <= GRACE_DAYS;
    }

    /** Unburied past the grace days: their shade may walk. */
    public static boolean restless(Departed d, long day) {
        return !d.buried() && !d.risen && day - d.bodyDay() > GRACE_DAYS;
    }

    public static boolean townHasRestless(Collection<Departed> dead, UUID town, long day) {
        for (Departed d : dead) if (d.town.equals(town) && restless(d, day)) return true;
        return false;
    }

    /** The mood a town's people lose today to the dead walking. */
    public static double shadePenalty(Collection<Departed> dead, UUID town, long day) {
        return townHasRestless(dead, town, day) ? -SHADE_PENALTY : 0;
    }

    /**
     * Whether a shade may be raised now: it is night, the dead is restless, no shade of theirs walks already, and a
     * player is in the town with its ground loaded. Shades never come by day or to an empty town.
     */
    public static boolean maySpawnShade(Departed d, long day, boolean night, boolean shadeAlive, boolean playerInTown) {
        return night && restless(d, day) && !shadeAlive && playerInTown;
    }
}
