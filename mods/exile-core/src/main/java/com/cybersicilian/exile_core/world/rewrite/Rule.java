package com.cybersicilian.exile_core.world.rewrite;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * One station rule from {@code exile/structure_rewrites}: blocks matching {@code from} (with a block of {@code near}
 * within {@code radius}, when it names one) become the first of {@code to} that names a registered block. A target may
 * carry a placeholder, filled from the building around the block:
 * <ul>
 *   <li>{@code {wood}}: the block's own wood, then the woods around it, most common first, each also by its mod's
 *   name for it ({@code meadow_pine}) and its aliases.</li>
 *   <li>{@code {material}}: the stone around it, read through {@code materials}, whose keys are parts of block ids
 *   ({@code "cobble"}) and whose values fill the placeholder ({@code "cobblestone"}); the first key a block's id
 *   holds counts it, and the most common material is tried first.</li>
 * </ul>
 * A rule none of whose targets resolve leaves the block to the next rule.
 */
record Rule(BlockMatch from, List<String> to, @Nullable BlockMatch near, int radius,
            List<Map.Entry<String, String>> materials, List<Stamp> stamps) {
    /** How far around a block its building's wood and stone are read. */
    private static final int AROUND = 2;
    /** Endings of a wood's block ids, longest first, so {@code _wall_hanging_sign} wins over {@code _sign}. */
    private static final List<String> WOOD_PIECES = List.of("_wall_hanging_sign", "_hanging_sign", "_pressure_plate",
            "_fence_gate", "_wall_sign", "_trapdoor", "_planks", "_hyphae", "_button", "_stairs", "_fence", "_slab",
            "_door", "_sign", "_stem", "_log", "_wood");
    private static final Map<String, Optional<Block>> RESOLVED = new ConcurrentHashMap<>();

    static Rule parse(JsonObject json) {
        List<String> to = new ArrayList<>();
        JsonElement t = json.get("to");
        if (t.isJsonArray()) t.getAsJsonArray().forEach(e -> to.add(e.getAsString()));
        else to.add(t.getAsString());
        BlockMatch near = json.has("near") ? BlockMatch.parse(json.get("near")) : null;
        List<Map.Entry<String, String>> materials = new ArrayList<>();
        if (json.has("materials")) {
            GsonHelper.getAsJsonObject(json, "materials").entrySet()
                    .forEach(e -> materials.add(Map.entry(e.getKey(), e.getValue().getAsString())));
        }
        List<Stamp> stamps = new ArrayList<>();
        if (json.has("stamps")) GsonHelper.getAsJsonArray(json, "stamps").forEach(e -> stamps.add(Stamp.parse(e.getAsJsonObject())));
        return new Rule(BlockMatch.parse(json.get("from")), List.copyOf(to), near,
                GsonHelper.getAsInt(json, "radius", 3), List.copyOf(materials), List.copyOf(stamps));
    }

    /** Whether this rule may take the block at {@code i}: it matches, and the condition it names is nearby. */
    boolean applies(Piece piece, int i) {
        return from.test(piece.world(i)) && (near == null || piece.near(piece.pos(i), radius, near));
    }

    /** The block this rule puts at {@code i}, or empty when none of its targets resolve there. */
    Optional<Block> target(Piece piece, int i, Map<String, List<String>> aliases) {
        Fills fills = new Fills(piece, i, aliases);
        for (String pattern : to) {
            Optional<Block> b = fills.block(pattern);
            if (b.isPresent()) return b;
        }
        return Optional.empty();
    }

    /** The first target that needs no building to fill it (no placeholder), for blocks placed outside a template. */
    Optional<Block> plainTarget() {
        for (String pattern : to) {
            if (pattern.contains("{")) continue;
            Optional<Block> b = resolve(pattern);
            if (b.isPresent()) return b;
        }
        return Optional.empty();
    }

    Fills fills(Piece piece, int i, Map<String, List<String>> aliases) {
        return new Fills(piece, i, aliases);
    }

    /** Fills a target's placeholders from the building around index {@code i}, each list read once. */
    final class Fills {
        private final Piece piece;
        private final int i;
        private final Map<String, List<String>> aliases;
        private List<String> woods;
        private List<String> stones;

        Fills(Piece piece, int i, Map<String, List<String>> aliases) {
            this.piece = piece;
            this.i = i;
            this.aliases = aliases;
        }

        /** The block a pattern names here ({@code {wood}} and {@code {material}} filled), or empty. */
        Optional<Block> block(String pattern) {
            if (pattern.contains("{wood}")) {
                if (woods == null) woods = woods(piece, i, aliases);
                return first(pattern, "{wood}", woods);
            }
            if (pattern.contains("{material}")) {
                if (stones == null) stones = piece.around(piece.pos(i), AROUND, id -> material(id.getPath()));
                return first(pattern, "{material}", stones);
            }
            return resolve(pattern);
        }
    }

    @Nullable
    private String material(String path) {
        for (Map.Entry<String, String> e : materials) {
            if (path.contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    private static Optional<Block> first(String pattern, String hole, List<String> fills) {
        for (String fill : fills) {
            Optional<Block> b = resolve(pattern.replace(hole, fill));
            if (b.isPresent()) return b;
        }
        return Optional.empty();
    }

    static Optional<Block> resolve(String id) {
        return RESOLVED.computeIfAbsent(id, BlockMatch::block);
    }

    /** The woods to try at {@code i}: the block's own, then its building's, each with its mod's name and aliases. */
    private static List<String> woods(Piece piece, int i, Map<String, List<String>> aliases) {
        Set<String> out = new LinkedHashSet<>();
        ResourceLocation own = BuiltInRegistries.BLOCK.getKey(piece.world(i).getBlock());
        String w = woodOf(own.getPath());
        if (w != null) expand(own.getNamespace(), w, aliases, out);
        for (String around : piece.around(piece.pos(i), AROUND, id -> {
            String wood = woodOf(id.getPath());
            return wood == null ? null : id.getNamespace() + ":" + wood;
        })) {
            int colon = around.indexOf(':');
            expand(around.substring(0, colon), around.substring(colon + 1), aliases, out);
        }
        return List.copyOf(out);
    }

    private static void expand(String namespace, String wood, Map<String, List<String>> aliases, Set<String> out) {
        out.add(wood);
        if (!namespace.equals("minecraft")) out.add(namespace + "_" + wood);
        out.addAll(aliases.getOrDefault(wood, List.of()));
    }

    /** The wood a block id is a piece of ({@code spruce} for {@code stripped_spruce_log}), or null. */
    @Nullable
    static String woodOf(String path) {
        String p = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
        for (String piece : WOOD_PIECES) {
            if (p.endsWith(piece) && p.length() > piece.length()) return p.substring(0, p.length() - piece.length());
        }
        return null;
    }

    /** {@code to}'s default state with every property {@code from} shares by name and value (facing, axis, lit...). */
    static BlockState carry(BlockState from, Block to) {
        BlockState out = to.defaultBlockState();
        for (Property<?> p : out.getProperties()) {
            Property<?> mine = from.getBlock().getStateDefinition().getProperty(p.getName());
            if (mine != null) out = set(out, p, valueName(mine, from));
        }
        return out;
    }

    private static <T extends Comparable<T>> String valueName(Property<T> p, BlockState s) {
        return p.getName(s.getValue(p));
    }

    static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> p, String value) {
        Optional<T> v = p.getValue(value);
        return v.isPresent() ? state.setValue(p, v.get()) : state;
    }
}
