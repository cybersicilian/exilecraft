package com.cybersicilian.exile_legends.calling;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Who is called, what they ask for, and what they make (Living world tab, idea 8). No Minecraft types.
 *
 * <p>Daily, each townsperson with a craft skill at {@link #MIN_LEVEL} or more has a {@link #TOWNSPERSON_CHANCE}
 * chance to be called, a player at {@link #PLAYER_MIN_LEVEL} a {@link #PLAYER_CHANCE} chance; at most
 * {@link #MAX_OPEN} callings are open on the server and one per town.
 */
public final class CallingRules {
    /** Commons townsperson skill ids (Exile Core skill ids) that count as craft. */
    public static final List<String> CRAFT_SKILLS = List.of("smithing", "tailoring", "arcana", "engineering");
    public static final int MIN_LEVEL = 40;
    public static final double TOWNSPERSON_CHANCE = 0.01;
    public static final int PLAYER_MIN_LEVEL = 50;
    public static final double PLAYER_CHANCE = 0.004;
    public static final int MAX_OPEN = 3;
    public static final int MIN_COMMON = 2;
    public static final int MAX_COMMON = 4;

    /** A maker who might be called: their id and their level in each craft skill. */
    public record Candidate(UUID id, UUID town, Map<String, Integer> levels) {
        /** Their best craft skill at or above {@code min}, if any. */
        public Optional<String> bestCraft(int min) {
            String best = null;
            int lvl = min - 1;
            for (String s : CRAFT_SKILLS) {
                int l = levels.getOrDefault(s, 0);
                if (l > lvl) {
                    best = s;
                    lvl = l;
                }
            }
            return Optional.ofNullable(best);
        }
    }

    /** One line of a skill's need list in data: an item id or "#tag", a count range. */
    public record NeedEntry(String what, int min, int max) {
    }

    /** A skill's need pool: common lines (2 to 4 are picked) and rare lines (one is picked). */
    public record NeedPool(List<NeedEntry> common, List<NeedEntry> rare) {
    }

    /** A verb a relic can carry, and the base items it may be made on. */
    public record TraitEntry(String id, List<String> bases) {
    }

    /** A maker grieving a failed calling: this much off their mood (Commons' modifiers cap at 25)... */
    public static final double GRIEF = -20;
    /** ...for this many town days after the failure (#172). */
    public static final int GRIEF_DAYS = 5;

    private CallingRules() {
    }

    /** The mood offset for someone grieving until settlement day {@code until} (null: not grieving), on {@code day}. */
    public static double griefOffset(Long until, long day) {
        return until != null && day < until ? GRIEF : 0;
    }

    /**
     * Who is called today among {@code candidates} (townsfolk, not players), skipping towns that already have a
     * calling open. Rolls once per candidate; the first hit wins.
     */
    public static Optional<Candidate> callTownsperson(Collection<Candidate> candidates, Set<UUID> busyTowns, int open,
                                                      Random rng) {
        if (open >= MAX_OPEN) return Optional.empty();
        for (Candidate c : candidates) {
            if (c.town() != null && busyTowns.contains(c.town())) continue;
            if (c.bestCraft(MIN_LEVEL).isEmpty()) continue;
            if (rng.nextDouble() < TOWNSPERSON_CHANCE) return Optional.of(c);
        }
        return Optional.empty();
    }

    public static boolean callPlayer(Candidate player, Set<UUID> alreadyCalled, int open, Random rng) {
        if (open >= MAX_OPEN || alreadyCalled.contains(player.id())) return false;
        return player.bestCraft(PLAYER_MIN_LEVEL).isPresent() && rng.nextDouble() < PLAYER_CHANCE;
    }

    /** Three to five needs: two to four common lines, then one rare line (count 1). */
    public static List<Calling.Need> needs(NeedPool pool, Random rng) {
        List<Calling.Need> out = new ArrayList<>();
        List<NeedEntry> common = new ArrayList<>(pool.common());
        int n = Math.min(common.size(), MIN_COMMON + rng.nextInt(MAX_COMMON - MIN_COMMON + 1));
        for (int i = 0; i < n; i++) {
            NeedEntry e = common.remove(rng.nextInt(common.size()));
            int count = e.min() + (e.max() > e.min() ? rng.nextInt(e.max() - e.min() + 1) : 0);
            out.add(new Calling.Need(e.what(), Math.max(1, count), false));
        }
        if (!pool.rare().isEmpty()) {
            NeedEntry r = pool.rare().get(rng.nextInt(pool.rare().size()));
            out.add(new Calling.Need(r.what(), Math.max(1, r.min()), true));
        }
        return out;
    }

    /** What happens to a townsperson who failed the call: half leave town, half stay and grieve. */
    public static boolean leavesOnFailure(Random rng) {
        return rng.nextBoolean();
    }
}
