package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * What a town's stores would dress a commissioned building in (docs/commissions.md): the stores' blocks grouped into
 * material families, the rule's choice among them ({@link Commission#dress}), and that choice written as the planner's
 * roles ({@code wall=minecraft:bricks,frame=minecraft:spruce_log,...}).
 *
 * <p>A wood family is any {@code <ns>:<name>_planks} the game has, with its log or stem, stairs, slab and door found
 * by name, so every mod's wood counts without a list. Masonry families are the few listed in {@link #MASONRY}. A
 * family's stock is counted in blocks it would make: a log is four planks, raw stone its bricks.
 */
public final class Dressing {
    private Dressing() {}

    /** A masonry family: its wall block, what else counts toward it (raw stone for bricks), and its stairs and slab stem. */
    private record Masonry(String wall, List<String> also, String stem) {}

    private static final List<Masonry> MASONRY = List.of(
            new Masonry("minecraft:stone_bricks", List.of("minecraft:stone"), "minecraft:stone_brick"),
            new Masonry("minecraft:cobblestone", List.of(), "minecraft:cobblestone"),
            new Masonry("minecraft:bricks", List.of(), "minecraft:brick"),
            new Masonry("minecraft:sandstone", List.of("minecraft:cut_sandstone", "minecraft:smooth_sandstone"), "minecraft:sandstone"),
            new Masonry("minecraft:deepslate_bricks", List.of("minecraft:cobbled_deepslate", "minecraft:polished_deepslate"), "minecraft:deepslate_brick"),
            new Masonry("minecraft:mud_bricks", List.of("minecraft:packed_mud"), "minecraft:mud_brick"),
            new Masonry("minecraft:terracotta", List.of("minecraft:white_terracotta"), ""));

    /** The families the stores hold anything of, with how much. */
    public static List<Commission.Family> families(Map<ResourceLocation, Long> stock) {
        Map<String, Long> wood = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Long> e : stock.entrySet()) {
            String id = e.getKey().toString();
            for (String[] part : new String[][] {{"_planks", "1"}, {"_log", "4"}, {"_stem", "4"}, {"_stairs", "1"}, {"_slab", "1"}}) {
                if (!id.endsWith(part[0])) continue;
                String family = id.substring(0, id.length() - part[0].length()).replace(":stripped_", ":");
                if (has(family + "_planks")) wood.merge(family, e.getValue() * Integer.parseInt(part[1]), Long::sum);
            }
        }
        List<Commission.Family> out = new ArrayList<>();
        wood.forEach((family, n) -> out.add(new Commission.Family(family, true, n)));
        for (Masonry m : MASONRY) {
            long n = stock.getOrDefault(ResourceLocation.parse(m.wall()), 0L);
            for (String a : m.also()) n += stock.getOrDefault(ResourceLocation.parse(a), 0L);
            if (n > 0) out.add(new Commission.Family(m.wall(), false, n));
        }
        return out;
    }

    /** The dress as the planner reads it: one {@code role=block} for each part whose block the game has; "" for the tradition's own. */
    public static String roles(Commission.Dress d, Map<ResourceLocation, Long> stock) {
        Map<String, String> roles = new LinkedHashMap<>();
        if (!d.frame().isEmpty()) {
            String log = has(d.frame() + "_log") ? d.frame() + "_log" : d.frame() + "_stem";
            put(roles, log, "frame", "cap");
            put(roles, d.roof() + "_stairs", "pitch", "edge", "bracket");
            put(roles, d.roof() + "_slab", "ridge");
            put(roles, d.frame() + "_door", "door");
        }
        if (!d.floor().isEmpty()) put(roles, d.floor() + "_planks", "floor", "ceiling");
        if (!d.wall().isEmpty()) {
            Optional<Masonry> stone = MASONRY.stream().filter(m -> m.wall().equals(d.wall())).findFirst();
            if (stone.isPresent()) {
                put(roles, d.wall(), "wall", "foot");
                if (!stone.get().stem().isEmpty()) {
                    put(roles, stone.get().stem() + "_stairs", "sill");
                    put(roles, stone.get().stem() + "_slab", "sillcap");
                }
            } else {
                put(roles, d.wall() + "_planks", "wall");
            }
        }
        String preferred = d.wall().contains("stone_bricks") ? "chipped:square_leaded_glass_pane"
                : d.wall().contains("deepslate") ? "chipped:small_diamond_leaded_glass_pane"
                : d.wall().contains("sandstone") ? "chipped:raster_leaded_glass_pane"
                : d.wall().equals("minecraft:bricks") ? "chipped:large_diamond_leaded_glass_pane"
                : "exile_wilderness:crude_glass_pane";
        List<String> panes = new ArrayList<>(List.of(preferred, "exile_wilderness:crude_glass_pane",
                "exile_wilderness:crystal_glass_pane", "chipped:square_leaded_glass_pane",
                "minecraft:white_stained_glass_pane"));
        stock.keySet().stream().map(ResourceLocation::toString).sorted()
                .filter(id -> id.startsWith("minecraft:") && id.endsWith("_stained_glass_pane")
                        || id.startsWith("chipped:") && id.endsWith("_leaded_glass_pane"))
                .filter(id -> !panes.contains(id)).forEach(panes::add);
        String pane = panes.stream().filter(Dressing::has)
                .filter(id -> stock.getOrDefault(ResourceLocation.parse(id), 0L) > 0)
                .findFirst().orElseGet(() -> panes.stream().filter(Dressing::has).findFirst()
                        .orElse("exile_wilderness:crude_glass_pane"));
        roles.put("pane", pane);
        StringBuilder out = new StringBuilder();
        roles.forEach((role, block) -> out.append(out.isEmpty() ? "" : ",").append(role).append('=').append(block));
        return out.toString();
    }

    private static void put(Map<String, String> roles, String block, String... as) {
        if (has(block)) for (String role : as) roles.put(role, block);
    }

    private static boolean has(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }
}
