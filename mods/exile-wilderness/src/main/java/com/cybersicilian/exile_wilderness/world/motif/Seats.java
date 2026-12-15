package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * Stairs with arms (an open trapdoor or a wall sign hugging a stair's side) are a seat: one stair a Handcrafted chair,
 * a straight row of two to four a Handcrafted couch, of the stairs' wood, facing where a sitter on the stairs would
 * look. The arms go, since the chair and couch have their own. A row that turns a corner or runs longer is a bench or
 * a stand and stays. 1,127 arms in the pack's templates (2026-12-02 scan), most of them couches in Dungeons and
 * Taverns' donjons.
 */
final class Seats implements Motif {
    private static final List<String> CHAIR = List.of("handcrafted:{wood}_chair", "everycomp:hc/{ns}/{wood}_chair",
            "mcwfurnitures:{wood}_chair", "furniture:{wood}_desk_chair");
    private static final List<String> COUCH = List.of("handcrafted:{wood}_couch", "everycomp:hc/{ns}/{wood}_couch",
            "handcrafted:{wood}_bench", "furniture:{wood}_bench");
    private static final int MAX_ROW = 4;

    @Override
    public String id() {
        return "seat";
    }

    @Override
    public boolean starts(BlockState template) {
        Block block = template.getBlock();
        return block instanceof TrapDoorBlock || block instanceof WallSignBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos arm, BlockState state) {
        Direction in = inward(state);
        BlockPos first = in == null ? null : arm.relative(in);
        BlockState seat = first == null ? null : view.at(first);
        if (seat == null || !isSeat(view, first, seat) || view.taken(first)) {
            return;
        }
        Direction back = seat.getValue(StairBlock.FACING); // the stair's tall side is its backrest
        if (back.getAxis() == in.getAxis()) {
            return; // an arm on the front or back is no arm
        }
        List<BlockPos> row = new ArrayList<>();
        BlockPos next = first;
        while (row.size() <= MAX_ROW && sameSeat(view, next, seat)) {
            row.add(next);
            next = next.relative(in);
        }
        BlockPos end = next; // just past the row's far end: the other arm, if it has one
        BlockState past = view.at(end);
        if (row.size() > MAX_ROW || past != null && past.getBlock() instanceof StairBlock) {
            return;
        }
        List<String> family = row.size() == 1 ? CHAIR : COUCH;
        WoodPieces.find(seat.getBlock(), family).ifPresent(block -> {
            Direction face = back.getOpposite();
            for (BlockPos p : row) {
                BlockState piece = PieceView.with(block.defaultBlockState(), "facing", face.getSerializedName());
                if (row.size() > 1) {
                    boolean left = row.contains(p.relative(face.getCounterClockWise()));
                    boolean right = row.contains(p.relative(face.getClockWise()));
                    piece = PieceView.with(piece, "shape", left && right ? "middle" : left ? "left" : "right");
                }
                view.put(p, piece);
            }
            view.put(arm, Blocks.AIR.defaultBlockState());
            if (past != null && inward(past) == in.getOpposite()) {
                view.put(end, Blocks.AIR.defaultBlockState()); // the far arm
            }
        });
    }

    /** From an arm toward the block it hugs: an open trapdoor's panel side, a wall sign's wall. */
    @Nullable
    private static Direction inward(BlockState arm) {
        if (arm.getBlock() instanceof TrapDoorBlock && arm.getValue(TrapDoorBlock.OPEN)) {
            return arm.getValue(TrapDoorBlock.FACING).getOpposite();
        }
        if (arm.getBlock() instanceof WallSignBlock) {
            return arm.getValue(WallSignBlock.FACING).getOpposite();
        }
        return null;
    }

    /** A plain stair one can sit on: bottom half, straight, dry, with room above. */
    private static boolean isSeat(PieceView view, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                && state.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT
                && !state.getValue(BlockStateProperties.WATERLOGGED) && !view.isSolid(pos.above());
    }

    private static boolean sameSeat(PieceView view, BlockPos pos, BlockState first) {
        BlockState state = view.at(pos);
        return state != null && state.is(first.getBlock()) && isSeat(view, pos, state) && !view.taken(pos)
                && state.getValue(StairBlock.FACING) == first.getValue(StairBlock.FACING);
    }
}
