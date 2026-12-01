package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Engineering XP for building machines and for a machine's first run of each recipe (Skills and perks tab: Engineering
 * is trained by "building machines and multiblocks, a machine's first run of each recipe"). One ledger per player.
 * <ul>
 *   <li>Placing a machine pays its base XP once per position, so placing and breaking in one spot pays nothing more.
 *       The first machine of each kind pays {@link SkillRules#FIRST_MULTIPLIER} times.</li>
 *   <li>The first run of each recipe on a machine you built pays its base XP times the firsts multiplier, once. Later
 *       runs, and machines running on their own, pay nothing.</li>
 *   <li>Wrenching a broken machine back onto its spot (Field Repair, #1274) pays its base XP once per position, kept
 *       apart from the position's build payment.</li>
 * </ul>
 */
public final class EngineeringLedger {
    /** How many paid machine positions a player keeps; the oldest are forgotten first. */
    public static final int MAX_POSITIONS = 4096;

    private final Set<String> machinesBuilt = new LinkedHashSet<>();
    private final Set<String> recipesRun = new LinkedHashSet<>();
    private final Set<Long> paidPositions = new LinkedHashSet<>();

    /** The XP for placing machine {@code machineId} at {@code positionKey} (any stable key for the block's place). */
    public double place(String machineId, long positionKey, double baseXp) {
        if (!payPosition(positionKey, baseXp)) return 0;
        return machinesBuilt.add(machineId) ? baseXp * SkillRules.FIRST_MULTIPLIER : baseXp;
    }

    /** The XP for wrenching a broken machine back at {@code positionKey}: {@code baseXp} the first time, then nothing. */
    public double repair(long positionKey, double baseXp) {
        return payPosition(~positionKey, baseXp) ? baseXp : 0;   // ~ keeps repairs apart from the spot's build
    }

    private boolean payPosition(long key, double baseXp) {
        if (baseXp <= 0 || !paidPositions.add(key)) return false;
        while (paidPositions.size() > MAX_POSITIONS) paidPositions.remove(paidPositions.iterator().next());
        return true;
    }

    /** The XP for a machine's run of {@code recipeId}: the firsts rule once per recipe, then nothing. */
    public double firstRun(String recipeId, double baseXp) {
        if (baseXp <= 0 || !recipesRun.add(recipeId)) return 0;
        return baseXp * SkillRules.FIRST_MULTIPLIER;
    }

    public Set<String> machinesBuilt() { return machinesBuilt; }

    public Set<String> recipesRun() { return recipesRun; }

    public Set<Long> paidPositions() { return paidPositions; }

    /** Rebuilds a ledger from saved lists. */
    public static EngineeringLedger of(Collection<String> machines, Collection<String> recipes, Collection<Long> positions) {
        EngineeringLedger l = new EngineeringLedger();
        l.machinesBuilt.addAll(machines);
        l.recipesRun.addAll(recipes);
        l.paidPositions.addAll(positions);
        return l;
    }
}
