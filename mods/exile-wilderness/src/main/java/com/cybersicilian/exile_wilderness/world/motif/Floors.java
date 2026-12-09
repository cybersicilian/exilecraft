package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Shut trapdoors laid side by side as a floor (a walkway across a hall, a gallery, a loft, a deck) are a floor of the
 * trapdoors' own wood. Ian, 2026-12-03, of a walkway of trapdoors over a mossy hall: "you're also using trapdoors as a
 * motif here that's not appropriate". The walking surface keeps its height: a top-half trapdoor becomes a top slab; a
 * bottom-half one sinks into the block under it, as a top slab over a drop or as planks in the floor it lay on. Where
 * a block under a bottom-half floor is neither (a post, a lantern), the floor is bottom slabs instead, if a player
 * still stands under whatever is over it.
 *
 * <p>A floor is a group of shut trapdoors of one half touching side to side at one height, either holding a two-by-two
 * square and more than four trapdoors (four or fewer is a hatch), or a straight bridge of three or more with a drop
 * under every one and nothing solid beside it (a lone row beside a wall is a shelf or an awning: #1865). A group with
 * solid blocks over more than a quarter of it is a ceiling and stays. A trapdoor over a ladder or a stair is the
 * floor's hatch and stays a trapdoor in it; so does one of a wood with no slab (iron, copper).
 */
final class Floors implements Motif {
    private static final List<String> SLAB = List.of("{ns}:{wood}_slab", "minecraft:{wood}_slab");
    private static final List<String> PLANKS = List.of("{ns}:{wood}_planks", "minecraft:{wood}_planks");
    /** More trapdoors than any template's floor; a group stops growing here, so a freak piece stays cheap. */
    private static final int MOST = 4096;
    private static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    @Override
    public String id() {
        return "floor";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof TrapDoorBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (view.judged(pos) || !shut(state)) {
            return;
        }
        Half half = state.getValue(TrapDoorBlock.HALF);
        List<BlockPos> group = group(view, pos, half);
        if (!isFloor(view, group)) {
            return;
        }
        List<BlockPos> boards = new ArrayList<>(group.size());
        for (BlockPos board : group) {
            if (!isHatch(view, board)) {
                boards.add(board);
            }
        }
        if (half == Half.TOP) {
            boards.forEach(board -> slab(view, board, board, "top"));
        } else if (boards.stream().allMatch(board -> sinks(view, board))) {
            boards.forEach(board -> sink(view, board));
        } else if (boards.stream().noneMatch(board -> view.isSolid(board.above(2)))) {
            boards.forEach(board -> slab(view, board, board, "bottom"));
        }
    }

    /** Every shut trapdoor of this half joined side to side with {@code start} at its height, each noted as judged. */
    private static List<BlockPos> group(PieceView view, BlockPos start, Half half) {
        List<BlockPos> out = new ArrayList<>();
        LongOpenHashSet in = new LongOpenHashSet();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        in.add(start.asLong());
        while (!open.isEmpty() && out.size() < MOST) {
            BlockPos at = open.poll();
            out.add(at);
            view.judge(at);
            for (Direction side : AROUND) {
                BlockPos next = at.relative(side);
                BlockState there = view.at(next);
                if (there != null && shut(there) && there.getValue(TrapDoorBlock.HALF) == half && !view.taken(next)
                        && in.add(next.asLong())) {
                    open.add(next);
                }
            }
        }
        return out;
    }

    private static boolean isFloor(PieceView view, List<BlockPos> group) {
        int roofed = 0;
        for (BlockPos board : group) {
            roofed += view.isSolid(board.above()) ? 1 : 0;
        }
        if (roofed * 4 > group.size()) {
            return false; // a ceiling of trapdoors
        }
        return group.size() > 4 && hasSquare(group) || isBridge(view, group);
    }

    private static boolean hasSquare(List<BlockPos> group) {
        LongOpenHashSet in = new LongOpenHashSet(group.size());
        group.forEach(board -> in.add(board.asLong()));
        for (BlockPos board : group) {
            if (in.contains(board.east().asLong()) && in.contains(board.south().asLong())
                    && in.contains(board.south().east().asLong())) {
                return true;
            }
        }
        return false;
    }

    /** A straight row of three or more over a drop, with nothing solid on either side of it. */
    private static boolean isBridge(PieceView view, List<BlockPos> group) {
        if (group.size() < 3) {
            return false;
        }
        boolean alongX = group.stream().allMatch(board -> board.getZ() == group.get(0).getZ());
        boolean alongZ = group.stream().allMatch(board -> board.getX() == group.get(0).getX());
        if (!alongX && !alongZ) {
            return false;
        }
        Direction side = alongX ? Direction.NORTH : Direction.EAST;
        for (BlockPos board : group) {
            if (!view.isAir(board.below()) || view.isSolid(board.relative(side))
                    || view.isSolid(board.relative(side.getOpposite()))) {
                return false;
            }
        }
        return true;
    }

    /** The floor's way down: over a ladder, a vine, scaffolding or a stair, the trapdoor stays one. */
    private static boolean isHatch(PieceView view, BlockPos board) {
        BlockState below = view.at(board.below());
        return below != null && (below.is(BlockTags.CLIMBABLE) || below.getBlock() instanceof StairBlock);
    }

    /** A bottom-half board can sink into the block under it: air (a top slab there) or a plain full block (planks). */
    private static boolean sinks(PieceView view, BlockPos board) {
        return view.isAir(board.below()) || plainSolid(view, board.below());
    }

    private static void sink(PieceView view, BlockPos board) {
        if (view.isAir(board.below())) {
            slab(view, board, board.below(), "top");
            return;
        }
        Block wood = view.at(board).getBlock();
        WoodPieces.find(wood, PLANKS).ifPresent(planks -> {
            view.put(board.below(), planks.defaultBlockState());
            view.put(board, Blocks.AIR.defaultBlockState());
        });
    }

    /** The board's wood as a slab of this type at {@code at}; the board goes if the slab stands elsewhere. */
    private static void slab(PieceView view, BlockPos board, BlockPos at, String type) {
        WoodPieces.find(view.at(board).getBlock(), SLAB).ifPresent(slab -> {
            view.put(at, PieceView.with(slab.defaultBlockState(), "type", type));
            if (!at.equals(board)) {
                view.put(board, Blocks.AIR.defaultBlockState());
            }
        });
    }

    /** A full block with nothing kept in it (not a chest, a barrel or a spawner), so planks can take its place. */
    private static boolean plainSolid(PieceView view, BlockPos pos) {
        BlockState state = view.at(pos);
        return state != null && view.isSolid(pos) && !state.hasBlockEntity();
    }

    private static boolean shut(BlockState state) {
        return state.getBlock() instanceof TrapDoorBlock && !state.getValue(TrapDoorBlock.OPEN)
                && !state.getValue(TrapDoorBlock.WATERLOGGED);
    }
}
