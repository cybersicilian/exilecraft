package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.data.ExileAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Only a face the block renderer would completely cull loses its books. */
public final class BookcaseOcclusion {
    private BookcaseOcclusion() {}

    public static void changed(ServerLevel level, BlockPos pos, BlockState old, BlockState state) {
        // WorldGenRegion also calls onBlockStateChange. Never request live chunks from a
        // generation worker. startTickingChunk checks generated shelves once they are live.
        if (!level.getServer().isSameThread() || old == state || state.isAir()
                || level.restoringBlockSnapshots || !level.isLoaded(pos)) return;
        if (state.is(Blocks.CHISELED_BOOKSHELF)) {
            Direction front = state.getValue(HorizontalDirectionalBlock.FACING);
            if (old.is(Blocks.CHISELED_BOOKSHELF)) {
                // A hopper can fill a covered case. Never re-enter for the removals below.
                if (old.getValue(HorizontalDirectionalBlock.FACING) != front || gainedBook(old, state)) {
                    check(level, pos, state, front);
                }
                return;
            }
            check(level, pos, state, front);
        }
        if (!state.canOcclude()) return;
        for (Direction out : Direction.Plane.HORIZONTAL) {
            BlockPos shelf = pos.relative(out);
            if (!level.isLoaded(shelf)) continue;
            BlockState neighbor = level.getBlockState(shelf);
            if (neighbor.is(Blocks.CHISELED_BOOKSHELF) || neighbor.is(Bookcases.CASES)) {
                check(level, shelf, neighbor, out.getOpposite());
            }
        }
    }

    private static boolean gainedBook(BlockState old, BlockState state) {
        for (var occupied : ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) {
            if (state.getValue(occupied) && !old.getValue(occupied)) return true;
        }
        return false;
    }

    /** At ticking distance the adjacent chunks are available. Include native-only saves. */
    public static void loaded(LevelChunk chunk) {
        Level level = chunk.getLevel();
        Bookcases cases = chunk.getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        if (cases != null) cases.forEachOccupied(pos -> {
            BlockState state = chunk.getBlockState(pos);
            if (state.is(Bookcases.CASES) && !state.hasBlockEntity()) {
                for (Direction face : Direction.Plane.HORIZONTAL) check(level, pos, state, face);
            }
        });
        for (BlockPos pos : chunk.getBlockEntitiesPos()) {
            BlockState state = chunk.getBlockState(pos);
            if (state.is(Blocks.CHISELED_BOOKSHELF)) {
                check(level, pos, state, state.getValue(HorizontalDirectionalBlock.FACING));
            }
        }
    }

    private static void check(Level level, BlockPos pos, BlockState state, Direction face) {
        boolean chiseled = state.is(Blocks.CHISELED_BOOKSHELF);
        if (chiseled ? state.getValue(HorizontalDirectionalBlock.FACING) != face : state.hasBlockEntity()) return;
        BlockPos cover = pos.relative(face);
        if (!level.isLoaded(cover) || Block.shouldRenderFace(state, level, pos, face, cover)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        long mask = chiseled ? (1L << (2 * Bookcases.CHISELED_COLUMNS)) - 1
                : ((1L << Bookcases.PER_FACE) - 1) << (face.get2DDataValue() * Bookcases.PER_FACE);
        BlockPos exit = opening(level, pos, face);
        Bookcases.release(chunk, pos, mask, book ->
                Containers.dropItemStack(level, exit.getX(), exit.getY(), exit.getZ(), book));
        if (chiseled && chunk.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf) {
            for (int i = 0; i < shelf.getContainerSize(); i++) {
                if (shelf.getItem(i).isEmpty()) continue;
                var book = shelf.removeItem(i, 1);
                Containers.dropItemStack(level, exit.getX(), exit.getY(), exit.getZ(), book);
            }
        }
    }

    /** Give items room to emerge, away from the new wall. */
    private static BlockPos opening(Level level, BlockPos pos, Direction face) {
        for (Direction dir : new Direction[]{Direction.UP, face.getOpposite(), face.getClockWise(),
                face.getCounterClockWise(), Direction.DOWN}) {
            BlockPos exit = pos.relative(dir);
            if (level.isLoaded(exit) && level.isEmptyBlock(exit)) return exit;
        }
        return pos;
    }
}
