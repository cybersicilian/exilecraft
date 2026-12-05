package com.cybersicilian.exile.rules.station;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.Set;

/**
 * One rung of a crafting station's ladder (docs/crafting-stations.md; Ian, 2026-12-03: "every component to have a
 * handful of tiers ... that require a higher world tier and skill level to use properly, and craft superior goods and
 * have perhaps more slots"). Pure data; {@link StationLadder} reads it.
 *
 * @param rank           1 for the first tier, counting up
 * @param station        the station block this tier stands on (several tiers may share one: a workbench, then a
 *                       workbench in its workroom); an upgrade in place swaps the block for the next tier's
 * @param act            the act (world tier) a crafter must have reached to work at this tier; below it the station
 *                       works as the highest tier their act allows
 * @param skill          the skill the tier trains and asks for
 * @param level          the skill level it asks for: below it the work is rougher and the tier's own recipes may
 *                       botch (soft, {@link com.cybersicilian.exile.rules.recipes.ReachRules}); never a lock
 * @param places         how many kinds of ingredient the work surface holds at once (its "slots")
 * @param ring           the largest recipe pattern it takes, as a grid ring (3 for 3x3 patterns, up to 6)
 * @param grade          the best grade its work comes out at, for a crafter at its level
 * @param unitsPerStroke how many ingredient units one stroke of its work verb works through
 * @param parts          the room kinds that must touch the station for this tier (its multiblock), by the workshop
 *                       scan of the ladder's domain; empty for a single block
 * @param workroom       whether the station must stand in its family's dedicated workroom (an enclosed room holding
 *                       no other family's stations; Ian, 2026-12-03)
 */
public record StationTier(int rank, String station, int act, Skill skill, int level, int places, int ring,
                          ForgeQuality grade, int unitsPerStroke, Set<String> parts, boolean workroom) {
    public StationTier {
        if (rank < 1) throw new IllegalArgumentException("rank from 1");
        if (station == null || station.isBlank()) throw new IllegalArgumentException("tier " + rank + " has no station");
        if (skill == null) throw new IllegalArgumentException("tier " + rank + " has no skill");
        if (places < 1 || places > 36) throw new IllegalArgumentException("places 1..36");
        if (ring < 1 || ring > 6) throw new IllegalArgumentException("ring 1..6");
        if (unitsPerStroke < 1) throw new IllegalArgumentException("units per stroke from 1");
        act = Math.max(0, act);
        level = Math.max(0, level);
        parts = Set.copyOf(parts);
    }

    /** Whether a room with these kinds, dedicated or not, carries this tier. */
    public boolean standsIn(Set<String> kinds, boolean dedicated) {
        return kinds.containsAll(parts) && (!workroom || dedicated);
    }
}
