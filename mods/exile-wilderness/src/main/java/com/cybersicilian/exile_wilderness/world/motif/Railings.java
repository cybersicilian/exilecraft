package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An open trapdoor standing on a floor with its panel over a drop (a loft's edge, a stairwell, a gallery, a flat
 * roof) is a railing: Macaw's balcony rail of the trapdoor's wood, railed on the panel's side. A trapdoor with no
 * balcony of its wood (iron, copper, a modded wood Every Compat skips) stays as it is. 2,217 such trapdoors in the
 * pack's templates (2026-12-02 scan), most in Dungeons and Taverns, Moog's and Terralith.
 */
final class Railings implements Motif {
    private static final List<String> BALCONY = List.of("mcwstairs:{wood}_balcony", "everycomp:mws/{ns}/{wood}_balcony");

    @Override
    public String id() {
        return "railing";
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
        Direction panel = state.getValue(TrapDoorBlock.FACING).getOpposite(); // an open trapdoor's panel side
        BlockPos out = pos.relative(panel);
        if (!view.isSet(pos.below()) || !view.isAir(out) || !view.isAir(out.below())) {
            return;
        }
        rail(view, pos, state, panel);
    }

    /** Stand the balcony rail of {@code trapdoor}'s wood at {@code pos}, railed on {@code panel}; none, nothing. */
    static void rail(PieceView view, BlockPos pos, BlockState trapdoor, Direction panel) {
        WoodPieces.find(trapdoor.getBlock(), BALCONY).ifPresent(balcony -> {
            BlockState rail = balcony.defaultBlockState();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                rail = PieceView.with(rail, side.getSerializedName(), Boolean.toString(side == panel));
            }
            view.put(pos, rail);
        });
    }
}
