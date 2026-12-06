package com.cybersicilian.exile.rules.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockLookup;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Finding a frame from the one block a player strikes (IE-style: strike any block of it). Pure: offsets only, the
 * world read through {@link BlockLookup} relative to the struck block.
 */
public final class FormSearch {
    private FormSearch() {}

    /** Where the controller would stand, relative to the struck block, and the pattern's rotation there. */
    public record Placement(int cx, int cy, int cz, int rotation) {}

    /** What a strike finds: a complete frame, or the nearest candidate and what it still lacks. */
    public sealed interface Result permits Found, Missing {
        Placement placement();
    }

    /** A frame found complete: where its controller stands relative to the struck block, and how it is turned. */
    public record Found(Placement placement) implements Result {}

    /** The nearest candidate and its wrong cells, relative to the controller (for the ghosts of what to build). */
    public record Missing(Placement placement, List<MultiblockPattern.Cell> cells) implements Result {}

    /**
     * Every placement in which the struck block could be one of the pattern's cells (the controller's too, when the
     * controller's key has matchers). Ordered by rotation, then cell order, without duplicates.
     */
    public static List<Placement> placements(MultiblockPattern pattern, BlockInfo struck) {
        Set<Placement> out = new LinkedHashSet<>();
        List<BlockMatcher> controllerKey = pattern.keys().get(pattern.controller());
        for (int r = 0; r < 4; r++) {
            if (controllerKey != null && BlockMatcher.anyMatches(controllerKey, struck)) out.add(new Placement(0, 0, 0, r));
            for (MultiblockPattern.Cell c : pattern.cells(r)) {
                List<BlockMatcher> ms = pattern.keys().get(c.key());
                if (ms != null && !FormLayout.isInterior(ms) && BlockMatcher.anyMatches(ms, struck))
                    out.add(new Placement(-c.dx(), -c.dy(), -c.dz(), r));
            }
        }
        return new ArrayList<>(out);
    }

    /** The cells (relative to the controller) that don't hold what the pattern asks, controller included when keyed. */
    public static List<MultiblockPattern.Cell> missing(MultiblockPattern pattern, BlockLookup aroundController, int rotation) {
        List<MultiblockPattern.Cell> out = new ArrayList<>();
        List<BlockMatcher> controllerKey = pattern.keys().get(pattern.controller());
        if (controllerKey != null && !BlockMatcher.anyMatches(controllerKey, aroundController.at(0, 0, 0)))
            out.add(new MultiblockPattern.Cell(0, 0, 0, pattern.controller()));
        for (MultiblockPattern.Cell c : pattern.cells(rotation)) {
            if (!BlockMatcher.anyMatches(pattern.keys().get(c.key()), aroundController.at(c.dx(), c.dy(), c.dz())))
                out.add(c);
        }
        return out;
    }

    /**
     * Strikes the block at the origin of {@code aroundStruck}: the first placement whose frame is complete, or, when
     * none is, the candidate missing the fewest cells (for the ghosts that show what to build), or nothing when the
     * struck block can't be part of this pattern at all.
     */
    public static Optional<Result> strike(MultiblockPattern pattern, BlockLookup aroundStruck) {
        Missing best = null;
        for (Placement p : placements(pattern, aroundStruck.at(0, 0, 0))) {
            BlockLookup aroundController = (x, y, z) -> aroundStruck.at(x + p.cx(), y + p.cy(), z + p.cz());
            List<MultiblockPattern.Cell> miss = missing(pattern, aroundController, p.rotation());
            if (miss.isEmpty()) return Optional.of(new Found(p));
            if (best == null || miss.size() < best.cells().size()) best = new Missing(p, miss);
        }
        return Optional.ofNullable(best);
    }
}
