package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A way structure builders misuse a block for a look the pack has a real block for: open trapdoors as a railing or as
 * shutters, a fence post capped as a table, stairs with trapdoor arms as a chair, a rail as a strap on a log. A motif
 * starts from the misused block, reads its surroundings in a {@link PieceView} and rewrites what it covers.
 *
 * <p>A motif keeps no state between calls (world generation places pieces from many threads), so what it decides about
 * a block depends only on the piece's blocks: every chunk of a large piece sees the same answer.
 */
public interface Motif {
    /** The name the config's {@code off} list uses. */
    String id();

    /** Whether a block of this kind can start the motif. Cheap and facing-blind: it is asked of every block placed. */
    boolean starts(BlockState template);

    /** Look around a starting block ({@code state} in world facing) and rewrite what the motif covers. */
    void apply(PieceView view, BlockPos pos, BlockState state);
}
