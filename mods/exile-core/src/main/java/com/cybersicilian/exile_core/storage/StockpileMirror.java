package com.cybersicilian.exile_core.storage;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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
