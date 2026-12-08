package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.neoforge.common.Tags;

/**
 * A short row of shut top-half trapdoors on an indoor wall, with room under them and the wall going on below, is a
 * shelf: Dusty Decorations' large shelf of the trapdoors' wood (a top board with brackets and a back rail, its board
 * where the trapdoor's was), its back to the wall. A chiselled variant of Handcrafted's shelf, so a kept block. Rows
 * longer than {@value #MAX_ROW}, rows over a door or a window (lintels and awnings), rows under a ceiling (cornices
 * and ceiling panels) and rows with no floor within reach under them (eaves) stay trapdoors, as do woods with no such
 * shelf. Part of the 5,970 shut top-half trapdoors over air in the pack's templates (2026-12-02 scan, #1865).
 *
 * <p>Dusty Decorations 2.3.2's {@code large_shelf}: {@code facing=north} has its back rail on the south side, so
 * {@code facing} points out of the wall.
 */
final class Shelves implements Motif {
    private static final List<String> SHELF = List.of("dustydecorations:{wood}_large_shelf");
    private static final int MAX_ROW = 4;
    /** How far under the shelf the floor may lie: a shelf at head height or lower. */
    private static final int REACH = 3;

    @Override
    public String id() {
        return "shelf";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof TrapDoorBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        Direction wall = wall(view, pos, state);
        if (wall == null) {
            return;
        }
        Direction along = wall.getClockWise();
        List<BlockPos> row = new ArrayList<>();
        row.add(pos);
        for (Direction way : new Direction[] {along, along.getOpposite()}) {
            BlockPos next = pos.relative(way);
            while (row.size() <= MAX_ROW && same(view, next, state) && wall(view, next, view.at(next)) == wall) {
                row.add(next);
                next = next.relative(way);
            }
        }
        if (row.size() > MAX_ROW) {
            return;
        }
        WoodPieces.find(state.getBlock(), SHELF).ifPresent(block -> {
            String out = wall.getOpposite().getSerializedName();
            BlockState shelf = PieceView.with(block.defaultBlockState(), "facing", out);
            for (BlockPos p : row) {
                view.put(p, shelf);
            }
        });
    }

    /** The side a shelf trapdoor's wall is on; null if {@code state} is no shelf trapdoor. */
    @Nullable
    private static Direction wall(PieceView view, BlockPos pos, BlockState state) {
        if (state.getValue(TrapDoorBlock.OPEN) || state.getValue(TrapDoorBlock.HALF) != Half.TOP
                || state.getValue(TrapDoorBlock.WATERLOGGED) || !view.isAir(pos.below())
                || view.isSolid(pos.above()) || !floorWithin(view, pos)) {
            return null;
        }
        Direction wall = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (view.isSolid(pos.relative(side))) {
                if (wall != null) {
                    return null; // a wall on two sides: a corner shelf or a bridge, not a lone row
                }
                wall = side;
            }
        }
        if (wall == null || view.isSolid(pos.relative(wall.getOpposite())) || !wallBelow(view, pos.relative(wall))) {
            return null;
        }
        return wall;
    }

    /** The wall goes on, solid and unglazed, under the shelf: not a lintel over a door or a window. */
    private static boolean wallBelow(PieceView view, BlockPos wallBlock) {
        BlockPos below = wallBlock.below();
        BlockState state = view.at(below);
        return view.isSolid(below) && !state.is(Tags.Blocks.GLASS_BLOCKS)
                && !(state.getBlock() instanceof DoorBlock);
    }

    private static boolean floorWithin(PieceView view, BlockPos pos) {
        for (int down = 2; down <= REACH + 1; down++) {
            if (view.isSet(pos.below(down))) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(PieceView view, BlockPos pos, BlockState first) {
        BlockState state = view.at(pos);
        return state != null && state.is(first.getBlock()) && !view.taken(pos);
    }
}
