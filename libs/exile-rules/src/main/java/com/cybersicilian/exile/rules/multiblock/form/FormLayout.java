package com.cybersicilian.exile.rules.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A formed machine laid out in the world: every cell it covers (the controller included, at 0,0,0), each with the part
 * it is. Uses go to the part under the crosshair through {@link #partAt}. {@link #cells()} are the cells forming replaces;
 * {@link #kept()} cells keep their own block (see {@link FormSpec}); neither list holds interior cells.
 *
 * <p>A cell whose key takes only {@code any} or {@code air} is <b>interior</b> (a greenhouse's beds, a storehouse's
 * floor space): it is part of the shape but not of the machine. Forming never replaces it, so what stands there
 * (crops, chests, air) stays a real block; {@link #interior()} lists those cells.</p>
 */
public final class FormLayout {
    /** One covered cell: its offset from the controller in world axes, its pattern key and its part name. */
    public record PartCell(int dx, int dy, int dz, char key, String part) {}

    private final List<PartCell> cells;
    private final List<PartCell> kept;
    private final List<MultiblockPattern.Cell> interior;
    private final List<MultiblockPattern.Cell> requiredAir;
    private final MultiblockPattern.Bounds bounds;
    private final Map<String, List<PartCell>> byPart = new HashMap<>();
    private final Map<Long, PartCell> byOffset = new HashMap<>();

    public FormLayout(MultiblockPattern pattern, int rotation, FormSpec spec) {
        List<PartCell> out = new ArrayList<>();
        List<PartCell> keptCells = new ArrayList<>();
        List<MultiblockPattern.Cell> open = new ArrayList<>();
        char controller = pattern.controller();
        if (spec.keep().contains(controller)) throw new IllegalArgumentException("the controller cell can't be kept");
        out.add(new PartCell(0, 0, 0, controller, spec.partOf(controller, controller)));
        for (MultiblockPattern.Cell c : pattern.cells(rotation)) {
            PartCell cell = new PartCell(c.dx(), c.dy(), c.dz(), c.key(), spec.partOf(c.key(), controller));
            if (spec.keep().contains(c.key())) keptCells.add(cell);
            else if (isInterior(pattern.keys().get(c.key()))) open.add(c);
            else out.add(cell);
        }
        this.cells = List.copyOf(out);
        this.kept = List.copyOf(keptCells);
        this.interior = List.copyOf(open);
        this.bounds = pattern.bounds(rotation);
        this.requiredAir = open.stream().filter(c -> {
            var allowed = pattern.keys().get(c.key());
            return allowed != null && allowed.contains(BlockMatcher.AIR) && !allowed.contains(BlockMatcher.ANY);
        }).toList();
        for (PartCell c : cells) byPart.computeIfAbsent(c.part(), key -> new ArrayList<>()).add(c);
        for (PartCell c : kept) byPart.computeIfAbsent(c.part(), key -> new ArrayList<>()).add(c);
        byPart.replaceAll((name, matches) -> List.copyOf(matches));
        for (PartCell c : cells) byOffset.put(pack(c.dx(), c.dy(), c.dz()), c);
    }

    /** The cells the machine covers and replaces with its parts, controller first. */
    public List<PartCell> cells() { return cells; }

    /** Cells left exactly as they are (block, state, block entity), named by part so a behaviour can find them. */
    public List<PartCell> kept() { return kept; }

    /** The shape's interior cells, left as they stand (relative to the controller). */
    public List<MultiblockPattern.Cell> interior() { return interior; }

    /** The stroke path, excluding interior space that may hold other blocks. */
    public List<MultiblockPattern.Cell> requiredAir() { return requiredAir; }

    public MultiblockPattern.Bounds bounds() { return bounds; }

    /** Whether a key's matchers take only {@code any} or {@code air}, which makes its cells interior. */
    public static boolean isInterior(List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) return true;
        for (BlockMatcher m : matchers) if (m.kind() != BlockMatcher.Kind.ANY && m.kind() != BlockMatcher.Kind.AIR) return false;
        return true;
    }

    /** The part at an offset from the controller, if the machine covers it. */
    public Optional<PartCell> partAt(int dx, int dy, int dz) {
        return Optional.ofNullable(byOffset.get(pack(dx, dy, dz)));
    }

    /** Every cell of one part, replaced or kept (a part may span several blocks). */
    public List<PartCell> cellsOf(String part) {
        return byPart.getOrDefault(part, List.of());
    }

    static long pack(int x, int y, int z) {
        return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
    }
}
