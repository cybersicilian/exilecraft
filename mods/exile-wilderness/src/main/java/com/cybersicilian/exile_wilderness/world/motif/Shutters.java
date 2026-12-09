package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * An open trapdoor laid flat against a wall beside a window (glass, a pane, bars or a Macaw's window in the wall next
 * to it) is a shutter: Macaw's shutter of its wood, folded back against the wall and hinged on the window's side, so a
 * click swings it shut over the glass. 1,428 in the pack's templates (2026-12-02 scan), most in Trek, Moog's End
 * Structures, vanilla villages and Moog's.
 *
 * <p>Macaw's shutter: its panel lies on the {@code facing.getCounterClockWise()} edge of its block; {@code hinge=left}
 * swings it over the block on the {@code facing.getOpposite()} side, {@code hinge=right} over the {@code facing}
 * side; {@code open=false} is the folded-back look (read from mcwwindows 2.4.2's models and placement).
 */
final class Shutters implements Motif {
    private static final List<String> SHUTTER = List.of("mcwwindows:{wood}_shutter", "everycomp:mcw/{ns}/{wood}_shutter");

    @Override
    public String id() {
        return "shutter";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof TrapDoorBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (!state.getValue(TrapDoorBlock.OPEN) || state.getValue(TrapDoorBlock.WATERLOGGED)) {
            return;
        }
        Direction wall = state.getValue(TrapDoorBlock.FACING).getOpposite(); // the panel lies against this side
        if (!view.isSolid(pos.relative(wall))) {
            return;
        }
        Direction window = windowSide(view, pos.relative(wall), wall);
        if (window == null) {
            return;
        }
        WoodPieces.find(state.getBlock(), SHUTTER).ifPresent(block -> {
            Direction facing = wall.getClockWise();
            BlockState shutter = PieceView.with(block.defaultBlockState(), "facing", facing.getSerializedName());
            shutter = PieceView.with(shutter, "hinge", window == facing.getOpposite() ? "left" : "right");
            view.put(pos, PieceView.with(shutter, "open", "false"));
        });
    }

    /** Which way along the wall the glazing lies, from the wall block the panel rests on; null with none. */
    @Nullable
    private static Direction windowSide(PieceView view, BlockPos wallBlock, Direction wall) {
        for (Direction side : new Direction[] {wall.getClockWise(), wall.getCounterClockWise()}) {
            BlockState next = view.at(wallBlock.relative(side));
            if (next != null && glazed(next)) {
                return side;
            }
        }
        return null;
    }

    private static boolean glazed(BlockState state) {
        return state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)
                || state.getBlock() instanceof IronBarsBlock
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("window");
    }
}
