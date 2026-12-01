package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Which ore a miner mines (pure rules, no Minecraft types). Ian, 2026-11-30: "Player picks the ore". The scan offers
 * every kind under the drill with at least {@link OreRichness#MIN_ORE} blocks, commonest first; the player picks one
 * on the miner's panel (a sample window, or the selector knob that turns to the next), and a miner nobody has set
 * (or whose pick the ground no longer offers) mines the commonest.
 */
public final class OreChoice {
    private OreChoice() {}

    /** The kinds worth mining, commonest first; ties go by name so a scan always lists them the same way. */
    public static List<String> offered(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .filter(e -> OreRichness.minable(e.getValue()))
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Every kind under the drill, commonest first (ties by name), at most {@code limit}: the sample windows on the
     * miner's panel, the offered kinds first and the lean ones after them as dusty windows.
     */
    public static List<String> ranked(Map<String, Integer> counts, int limit) {
        return counts.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    /** The kind mined: the player's pick while the ground offers it, else the commonest; null when nothing is offered. */
    public static @Nullable String resolve(List<String> offered, @Nullable String chosen) {
        if (offered.isEmpty()) return null;
        return chosen != null && offered.contains(chosen) ? chosen : offered.get(0);
    }

    /** The kind after {@code current} in offered order, wrapping round; the commonest when current is not offered. */
    public static @Nullable String next(List<String> offered, @Nullable String current) {
        if (offered.isEmpty()) return null;
        int at = current == null ? -1 : offered.indexOf(current);
        return at < 0 ? offered.get(0) : offered.get((at + 1) % offered.size());
    }
}
