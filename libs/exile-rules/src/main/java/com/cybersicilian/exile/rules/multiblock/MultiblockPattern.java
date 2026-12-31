package com.cybersicilian.exile.rules.multiblock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A structure as data (pure rules, no Minecraft classes): {@code layers} from the bottom up, each a list of rows from
 * the back (north) to the front (south), each row a string of key characters. One {@code controller} character marks
 * the controller block (it is the origin and is not checked); a space is a cell nobody cares about. Every other
 * character is a key into {@code keys}, which lists the {@link BlockMatcher}s that may fill it.
 *
 * <p>{@code addonSlots} are keys whose cells may instead hold one of the {@code addons} (upgrade blocks); those are
 * counted per kind, up to the kind's max. The pattern is written with its front to the south and matches in all four
 * rotations ({@link Facing}); {@link #match} says which one.
 */
public record MultiblockPattern(List<List<String>> layers, char controller, Map<Character, List<BlockMatcher>> keys,
                                Set<Character> addonSlots, List<AddonKind> addons) {

    /** One pattern cell as placed: its offset from the controller in world axes (x east, y up, z south). */
    public record Cell(int dx, int dy, int dz, char key) {}

    /** The offsets (inclusive) a rotation of the pattern spans, controller included. */
    public record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    public MultiblockPattern {
        if (layers.isEmpty()) throw new IllegalArgumentException("pattern has no layers");
        int rows = layers.get(0).size(), cols = layers.get(0).isEmpty() ? 0 : layers.get(0).get(0).length();
        if (rows == 0 || cols == 0) throw new IllegalArgumentException("pattern layer is empty");
        int seen = 0;
        for (List<String> layer : layers) {
            if (layer.size() != rows) throw new IllegalArgumentException("pattern layers differ in row count");
            for (String row : layer) {
                if (row.length() != cols) throw new IllegalArgumentException("pattern rows differ in length");
                for (char c : row.toCharArray()) {
                    if (c == controller) seen++;
                    else if (c != ' ' && !keys.containsKey(c)) throw new IllegalArgumentException("pattern key '" + c + "' has no matchers");
                }
            }
        }
        if (seen != 1) throw new IllegalArgumentException("pattern needs exactly one controller '" + controller + "', has " + seen);
        for (char c : addonSlots) if (!keys.containsKey(c)) throw new IllegalArgumentException("addon slot key '" + c + "' is not a key");
        layers = layers.stream().map(List::copyOf).toList();
        Map<Character, List<BlockMatcher>> copy = new LinkedHashMap<>();
        keys.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        keys = Map.copyOf(copy);
        addonSlots = Set.copyOf(addonSlots);
        addons = List.copyOf(addons);
    }

    /** Every checked cell (the controller and blanks left out) with the pattern turned {@code rotation} quarter turns. */
    public List<Cell> cells(int rotation) {
        int[] origin = controllerAt();
        int r = Math.floorMod(rotation, 4);
        List<Cell> out = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++) {
            List<String> layer = layers.get(y);
            for (int z = 0; z < layer.size(); z++) {
                String row = layer.get(z);
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    if (c == ' ' || c == controller) continue;
                    int dx = x - origin[0], dz = z - origin[2];
                    for (int i = 0; i < r; i++) { int t = dx; dx = -dz; dz = t; }   // a quarter turn clockwise
                    out.add(new Cell(dx, y - origin[1], dz, c));
                }
            }
        }
        return out;
    }

    /** The cells filled by one key, e.g. the interior of a building. */
    public List<Cell> cellsOf(char key, int rotation) {
        return cells(rotation).stream().filter(c -> c.key() == key).toList();
    }

    /** The box the structure spans, controller included. */
    public Bounds bounds(int rotation) {
        int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0;
        for (Cell c : cells(rotation)) {
            x0 = Math.min(x0, c.dx()); x1 = Math.max(x1, c.dx());
            y0 = Math.min(y0, c.dy()); y1 = Math.max(y1, c.dy());
            z0 = Math.min(z0, c.dz()); z1 = Math.max(z1, c.dz());
        }
        return new Bounds(x0, y0, z0, x1, y1, z1);
    }

    /** The furthest any rotation reaches from the controller on a horizontal axis (for "did something near me change"). */
    public int horizontalReach() {
        int reach = 0;
        for (Cell c : cells(0)) reach = Math.max(reach, Math.max(Math.abs(c.dx()), Math.abs(c.dz())));
        return reach;
    }

    /** Tries all four rotations, as {@link #match(BlockLookup, int)} from rotation 0. */
    public Optional<MultiblockMatch> match(BlockLookup world) { return match(world, 0); }

    /**
     * Tries all four rotations, {@code firstRotation} first (the one the controller already faces), and returns the
     * first that fits: every cell holds a block one of its key's matchers accepts, or (in an addon slot) an addon.
     */
    public Optional<MultiblockMatch> match(BlockLookup world, int firstRotation) {
        return match(world, firstRotation, (cell, state) -> false);
    }

    /** Only the recorded orientation may reuse a previously installed cell. All other turns
     * are construction attempts and must satisfy the current material rules. */
    public Optional<MultiblockMatch> match(BlockLookup world, int firstRotation,
            java.util.function.BiPredicate<Cell, BlockInfo> installed) {
        Map<Long, BlockInfo> seen = new HashMap<>();
        BlockLookup cached = (x, y, z) -> seen.computeIfAbsent(pack(x, y, z), k -> world.at(x, y, z));
        for (int i = 0; i < 4; i++) {
            int rotation = Math.floorMod(firstRotation + i, 4);
            MultiblockMatch m = tryRotation(cached, rotation, i == 0 ? installed : (cell, state) -> false);
            if (m != null) return Optional.of(m);
        }
        return Optional.empty();
    }

    private MultiblockMatch tryRotation(BlockLookup world, int rotation,
            java.util.function.BiPredicate<Cell, BlockInfo> installed) {
        Map<String, Integer> found = new LinkedHashMap<>();
        for (Cell c : cells(rotation)) {
            BlockInfo b = world.at(c.dx(), c.dy(), c.dz());
            if (addonSlots.contains(c.key())) {
                AddonKind kind = addonOf(b);
                if (kind != null) { found.merge(kind.name(), 1, Integer::sum); continue; }
            }
            if (!BlockMatcher.anyMatches(keys.get(c.key()), b) && !installed.test(c, b)) return null;
        }
        Map<String, Integer> counted = new LinkedHashMap<>();
        for (AddonKind k : addons) counted.put(k.name(), Math.min(found.getOrDefault(k.name(), 0), k.max()));
        return new MultiblockMatch(rotation, Facing.ofRotation(rotation), counted, found);
    }

    private AddonKind addonOf(BlockInfo b) {
        for (AddonKind k : addons) if (k.matches(b)) return k;
        return null;
    }

    private int[] controllerAt() {
        for (int y = 0; y < layers.size(); y++)
            for (int z = 0; z < layers.get(y).size(); z++) {
                int x = layers.get(y).get(z).indexOf(controller);
                if (x >= 0) return new int[] {x, y, z};
            }
        throw new IllegalStateException("controller vanished");
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
    }
}
