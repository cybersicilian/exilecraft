package com.cybersicilian.exile.rules.multiblock.plan;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * A multiblock pattern laid out as one concrete block per cell, so a builder (a player's plan, MineTorio's ghosts and
 * construction robots, a townsperson) can place it whole (Ian, 2026-12-05; docs/multiblocks.md § Plans, #2376).
 *
 * <p>The plan is the pattern as written: front to the south, rotation 0. Offsets count from the corner of its box
 * (x east, y up, z south), so they are all zero or more and {@code size} holds them all. A cell is open (left out)
 * when its key's first alternative is {@code air} or {@code any}: a doorway, an interior. Every other cell gets the
 * block {@link #choose} picks.</p>
 *
 * @param sizeX the box's width (east-west)
 * @param sizeY its height
 * @param sizeZ its depth (north-south)
 * @param cells the blocks to place, the controller included
 * @param unresolved keys no block could be found for (an empty tag, or a controller cell with no block); a plan
 *                   with any is incomplete and should not be offered
 */
public record BlockPlan(int sizeX, int sizeY, int sizeZ, List<Cell> cells, Set<Character> unresolved) {
    /** One block of the plan: its offset from the box's corner and the block id to place there. */
    public record Cell(int x, int y, int z, char key, String block) {}

    public BlockPlan {
        cells = List.copyOf(cells);
        unresolved = Set.copyOf(unresolved);
    }

    public boolean complete() { return unresolved.isEmpty() && !cells.isEmpty(); }

    /**
     * Lays out a pattern.
     *
     * @param controllerBlock the block that stands in the controller's cell when the pattern has no key for it (a
     *                        controller block registered in code, e.g. the storehouse's); empty when there is none
     * @param tagMembers      the block ids in a tag, in the tag's order
     * @param known           whether a block id exists in this game (a block of a mod that isn't loaded is skipped)
     * @param carried         how many of a block's item the builder carries (0 for none)
     */
    public static BlockPlan of(MultiblockPattern pattern, Optional<String> controllerBlock,
                               Function<String, List<String>> tagMembers, Predicate<String> known,
                               ToIntFunction<String> carried) {
        List<MultiblockPattern.Cell> all = new ArrayList<>(pattern.cells(0));
        all.add(new MultiblockPattern.Cell(0, 0, 0, pattern.controller()));
        MultiblockPattern.Bounds b = pattern.bounds(0);
        Map<Character, List<BlockMatcher>> keys = pattern.keys();
        List<Cell> out = new ArrayList<>();
        Set<Character> unresolved = new LinkedHashSet<>();
        for (MultiblockPattern.Cell c : all) {
            List<BlockMatcher> alts = keys.get(c.key());
            Optional<String> block;
            if (alts == null) {
                block = c.key() == pattern.controller() ? controllerBlock.filter(known) : Optional.empty();
                if (block.isEmpty()) { unresolved.add(c.key()); continue; }
            } else {
                if (open(alts)) continue;
                block = choose(alts, tagMembers, known, carried);
                if (block.isEmpty()) { unresolved.add(c.key()); continue; }
            }
            out.add(new Cell(c.dx() - b.minX(), c.dy() - b.minY(), c.dz() - b.minZ(), c.key(), block.get()));
        }
        return new BlockPlan(b.maxX() - b.minX() + 1, b.maxY() - b.minY() + 1, b.maxZ() - b.minZ() + 1, out, unresolved);
    }

    /** Whether a key's cells are left out of a plan: its first alternative is air or anything. */
    public static boolean open(List<BlockMatcher> alternatives) {
        if (alternatives.isEmpty()) return true;
        BlockMatcher.Kind first = alternatives.get(0).kind();
        return first == BlockMatcher.Kind.AIR || first == BlockMatcher.Kind.ANY;
    }

    /**
     * The block a plan places for one key: of every block the alternatives allow (exact ids and each tag's members,
     * in order, unknown ones skipped), the one the builder carries the most of; the first allowed block when they carry none of them.
     * Empty when the alternatives allow no concrete block.
     */
    public static Optional<String> choose(List<BlockMatcher> alternatives, Function<String, List<String>> tagMembers,
                                          Predicate<String> known, ToIntFunction<String> carried) {
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        for (BlockMatcher m : alternatives) {
            switch (m.kind()) {
                case EXACT -> allowed.add(m.value());
                case TAG -> allowed.addAll(tagMembers.apply(m.value()));
                default -> { }
            }
        }
        allowed.removeIf(known.negate());
        String best = null;
        int most = 0;
        for (String id : allowed) {
            int n = carried.applyAsInt(id);
            if (n > most) { most = n; best = id; }
        }
        if (best != null) return Optional.of(best);
        return allowed.stream().findFirst();
    }
}
