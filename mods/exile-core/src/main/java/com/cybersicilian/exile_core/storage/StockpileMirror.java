package com.cybersicilian.exile_core.storage;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The client's view of where the stockpiles are (#269): the owning corner posts loaded on this client, each of which
 * carries its stockpile's ground ({@link StickPostBlockEntity#ground}). With it the client predicts a pile the way the
 * server makes one ({@link #piles}), so using a block on its like in a stockpile shows no ghost placement beside it
 * for the tick before the server's answer.
 */
public final class StockpileMirror {
    private static final Set<StickPostBlockEntity> POSTS = ConcurrentHashMap.newKeySet();

    private StockpileMirror() {}

    static void loaded(StickPostBlockEntity post) {
        if (post.getLevel() != null && post.getLevel().isClientSide()) POSTS.add(post);
    }

    static void unloaded(StickPostBlockEntity post) { POSTS.remove(post); }

    /** A completed stockpile's live interior, seen from any of its four posts. Never load a chunk to draw a label. */
    @Nullable
    public static AABB groundAtCorner(Level level, StickPostBlockEntity post) {
        var ropes = post.ropes();
        if (ropes.size() != 2) return null;
        return cornerGround(post.getBlockPos(), ropes.get(0).to(), ropes.get(1).to(), owner -> {
            if (!level.isLoaded(owner) || !(level.getBlockEntity(owner) instanceof StickPostBlockEntity be)) return null;
            return be.ground();
        });
    }

    /** The two neighbours are opposite corners. Their minimum X and Z locate the one synced tally in constant time.
     * A bend in an unfinished rope is not a stockpile, even when it points toward another nearby tally. */
    @Nullable
    static AABB cornerGround(BlockPos post, BlockPos a, BlockPos b, Function<BlockPos, AABB> lookup) {
        if (post.getY() != a.getY() || post.getY() != b.getY()) return null;
        if (!(post.getX() == a.getX() && post.getZ() == b.getZ()
                || post.getX() == b.getX() && post.getZ() == a.getZ())) return null;
        int x = Math.min(a.getX(), b.getX()), z = Math.min(a.getZ(), b.getZ());
        AABB ground = lookup.apply(new BlockPos(x, post.getY(), z));
        return ground != null && ground.minX == x + 1 && ground.minZ == z + 1 && ground.minY == post.getY()
                && ground.maxX == Math.max(a.getX(), b.getX()) && ground.maxZ == Math.max(a.getZ(), b.getZ())
                ? ground : null;
    }

    /** Whether {@code pos} is a stockpile cell, as far as this client knows. */
    static boolean inStockpile(Level level, BlockPos pos) {
        Vec3 c = Vec3.atCenterOf(pos);
        for (StickPostBlockEntity post : POSTS) {
            if (post.isRemoved() || post.getLevel() != level) continue;
            AABB ground = post.ground();
            if (ground != null && ground.contains(c)) return true;
        }
        return false;
    }

    /**
     * The pile rule, on either side: the cell holds a pile of {@code block} with room for one more, or a single plain
     * {@code block} that becomes a pile of two.
     */
    static boolean piles(Level level, BlockPos pos, ItemStack stack, Block block, int per) {
        BlockState here = level.getBlockState(pos);
        if (here.is(StockpileRegistry.PILE.get())) {
            return level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile && !pile.isCrate() && pile.item() == stack.getItem() && pile.count() < per;
        }
        return per >= 2 && here.is(block) && !here.hasBlockEntity() && StockpileService.units(here) == 1;
    }
}
