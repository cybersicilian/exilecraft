package com.cybersicilian.exile_core.world.locality;

import com.cybersicilian.exile_core.world.locality.LocalityTable.Family;
import com.cybersicilian.exile_core.world.locality.LocalityTable.Kind;
import com.cybersicilian.exile_core.world.locality.LocalityTable.Member;
import com.cybersicilian.exile_core.world.locality.LocalityTable.Region;
import com.cybersicilian.exile_core.world.locality.LocalityTable.Wealth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Which of a piece's blocks a builder in {@code region} could not have had, and what they build with instead
 * (docs/material-locality.md). Plain Java over block ids, so it is tested without Minecraft and can be run offline
 * over the template library.
 *
 * <ol>
 *   <li>Fit the tier's furniture first. Only remaining blocks named by a family count toward imports.</li>
 *   <li>A family local to the region, or found anywhere, stays.</li>
 *   <li>A non-local family stays as an accent while the piece's wealth allows: smallest first, together at most the
 *   tier's accent share of the judged blocks, and luxury only for a tier that allows it. The bulk is always local.</li>
 *   <li>Every other non-local family becomes one of the region's own, most used first: the piece's largest import
 *   takes the region's first material not already in the piece, the next the second, so a building keeps two
 *   materials where it had two. Each cut becomes the same cut, or the nearest cut of the same shape (a cube, stairs,
 *   a slab, a wall or fence); a cut with no counterpart stays.</li>
 * </ol>
 */
public final class LocalMaterials {
    /** Cuts tried, in order, after the cut's own key, by shape. */
    private static final Map<String, List<String>> NEAREST = Map.of(
            "cube", List.of("bricks", "polished", "block", "planks", "smooth", "cut", "natural", "tiles"),
            "stairs", List.of("brick_stairs", "polished_stairs", "stairs", "smooth_stairs", "tile_stairs"),
            "slab", List.of("brick_slab", "polished_slab", "slab", "smooth_slab", "cut_slab", "tile_slab"),
            "wall", List.of("brick_wall", "polished_wall", "wall", "fence"));

    private LocalMaterials() {
    }

    /** The plan for one piece: block id to block id. Empty when nothing is out of place. */
    public static Map<String, String> plan(LocalityTable table, Region region, Wealth wealth, Map<String, Integer> counts,
                                           Predicate<String> available) {
        Map<String, Integer> byFamily = new LinkedHashMap<>();
        Map<String, String> out = new LinkedHashMap<>();
        int judged = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            String target = wealth.furnishing(e.getKey(), available);
            if (target != null) {
                out.put(e.getKey(), target);
                continue;
            }
            Member m = table.member(e.getKey());
            if (m == null) continue;
            byFamily.merge(m.family(), e.getValue(), Integer::sum);
            judged += e.getValue();
        }
        if (judged == 0) return out;
        List<Family> imports = new ArrayList<>();
        for (String name : byFamily.keySet()) {
            Family f = table.families().get(name);
            if (!region.local(f)) imports.add(f);
        }
        if (imports.isEmpty()) return out;
        // Accents: the smallest imports first, while the tier's share lasts.
        imports.sort((a, b) -> byFamily.get(a.name()) - byFamily.get(b.name()) != 0
                ? byFamily.get(a.name()) - byFamily.get(b.name()) : a.name().compareTo(b.name()));
        double budget = wealth.accentShare() * judged;
        List<Family> replaced = new ArrayList<>();
        for (Family f : imports) {
            int n = byFamily.get(f.name());
            if ((!f.luxury() || wealth.luxury()) && n <= budget) {
                budget -= n;
            } else {
                replaced.add(f);
            }
        }
        // The largest import takes the region's first material the piece lacks.
        replaced.sort((a, b) -> byFamily.get(b.name()) - byFamily.get(a.name()) != 0
                ? byFamily.get(b.name()) - byFamily.get(a.name()) : a.name().compareTo(b.name()));
        Map<Kind, Integer> next = new HashMap<>();
        for (Family f : replaced) {
            List<String> choices = choices(region.of(f.becomes()), byFamily, table, available);
            if (choices.isEmpty()) continue;
            int i = next.merge(f.becomes(), 1, Integer::sum) - 1;
            for (Map.Entry<String, String> cut : f.cuts().entrySet()) {
                if (!counts.containsKey(cut.getValue()) || out.containsKey(cut.getValue())) continue;
                String id = localCut(table, choices, i, LocalityTable.base(cut.getKey()), available);
                if (id != null && !id.equals(cut.getValue())) out.put(cut.getValue(), id);
            }
        }
        return out;
    }

    /**
     * One block of a structure built in code, which has no whole piece to weigh: a non-local block becomes the same
     * cut of the region's first material of its kind, unless the wealth keeps every import ({@code accent_share} 1, a
     * designed wonder) or it is luxury and the wealth allows luxury. Null when the block stays.
     */
    public static @Nullable String swap(LocalityTable table, Region region, Wealth wealth, String id, Predicate<String> available) {
        String furnishing = wealth.furnishing(id, available);
        if (furnishing != null) return furnishing;
        Member m = table.member(id);
        if (m == null) return null;
        Family f = table.families().get(m.family());
        if (region.local(f) || wealth.accentShare() >= 1 || (f.luxury() && wealth.luxury())) return null;
        List<String> choices = choices(region.of(f.becomes()), Map.of(), table, available);
        if (choices.isEmpty()) return null;
        String to = localCut(table, choices, 0, LocalityTable.base(m.key()), available);
        return to == null || to.equals(id) ? null : to;
    }

    // Basalt, for example, makes a wall's blocks but has no stair. Try the next local family for that cut.
    private static @Nullable String localCut(LocalityTable table, List<String> choices, int start, String key,
                                             Predicate<String> available) {
        for (int i = 0; i < choices.size(); i++) {
            String id = cut(table.families().get(choices.get((start + i) % choices.size())), key, available);
            if (id != null) return id;
        }
        return null;
    }

    /** The region's materials of a kind that the game has, those the piece lacks first. */
    private static List<String> choices(List<String> local, Map<String, Integer> inPiece, LocalityTable table,
                                        Predicate<String> available) {
        List<String> lacking = new ArrayList<>(), present = new ArrayList<>();
        for (String name : local) {
            Family f = table.families().get(name);
            if (f == null || f.cuts().values().stream().noneMatch(available)) continue;
            (inPiece.containsKey(name) ? present : lacking).add(name);
        }
        lacking.addAll(present);
        return lacking;
    }

    /** The cut of {@code to} for shape key {@code key}: the same key, else the nearest of its shape; null for none. */
    static @Nullable String cut(Family to, String key, Predicate<String> available) {
        List<String> tries = new ArrayList<>();
        tries.add(key);
        tries.addAll(NEAREST.getOrDefault(shape(key), List.of()));
        for (String k : tries) {
            for (String id : to.ids(k)) {
                if (available.test(id)) return id;
            }
        }
        return null;
    }

    /** A cut's shape: stairs, slab, wall (fences too), cube for the full blocks, else its own key (a door stays a door). */
    static String shape(String key) {
        if (key.endsWith("stairs")) return "stairs";
        if (key.endsWith("slab")) return "slab";
        if (key.endsWith("wall") || key.equals("fence")) return "wall";
        return switch (key) {
            case "block", "bricks", "polished", "planks", "smooth", "cut", "natural", "tiles", "chiseled", "cracked",
                 "pillar", "log", "wood", "stripped_log", "stripped_wood", "mosaic" -> "cube";
            default -> key;
        };
    }
}
