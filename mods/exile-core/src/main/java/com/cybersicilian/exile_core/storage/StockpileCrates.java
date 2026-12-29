package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Loose goods use the same physical pile block as stored blocks, with one crate per occupied cell. */
final class StockpileCrates {
    private StockpileCrates() {}

    /** A plain use tops up this crate or starts one on the face above. Leave sneaking for ordinary item use. */
    static boolean deposit(Player player, Level level, BlockPos clicked, Direction face, ItemStack stack) {
        if (player.isSpectator() || !player.mayBuild() || stack.isEmpty() || StorageRules.isPlaceable(stack)) return false;
        boolean simulate = level.isClientSide();
        BlockPos at = clicked;
        int moved = 0;
        if (level.getBlockState(at).is(StockpileRegistry.PILE.get()) && inside(level, at) && level.mayInteract(player, at)) {
            moved = topUp(level, at, stack, simulate);
        }
        if (moved == 0) {
            if (face != Direction.UP) return false;
            at = clicked.above();
            if (!inside(level, at) || !level.mayInteract(player, at)) return false;
            moved = place(level, at, stack, simulate);
        }
        if (moved == 0) return false;
        if (!simulate) {
            if (!player.getAbilities().instabuild) stack.shrink(moved);
            level.playSound(null, at, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        }
        return true;
    }

    private static boolean inside(Level level, BlockPos at) {
        return level instanceof ServerLevel server ? StockpileData.get(server).containing(at) != null
                : StockpileMirror.inStockpile(level, at);
    }

    static int topUp(Level level, BlockPos at, ItemStack stack, boolean simulate) {
        if (!(level.getBlockEntity(at) instanceof StockpilePileBlockEntity pile)
                || !pile.isCrate() || !pile.matches(stack)) return 0;
        int room = Stockpiles.crateCapacity(stack.getMaxStackSize()) - pile.count();
        if (room <= 0) return 0;
        int moved = Math.min(room, stack.getCount());
        if (!simulate) pile.add(moved);
        return moved;
    }

    /** The caller checks the yard boundary and support. Never replace another stored item or trap a player. */
    static int place(Level level, BlockPos at, ItemStack stack, boolean simulate) {
        BlockState pile = StockpileRegistry.PILE.get().defaultBlockState();
        if (!level.getBlockState(at).isAir() || !level.isUnobstructed(pile, at, CollisionContext.empty())) return 0;
        int moved = Math.min(stack.getCount(), Stockpiles.crateCapacity(stack.getMaxStackSize()));
        if (!simulate) {
            if (!level.setBlock(at, pile, Block.UPDATE_ALL)) return 0;
            if (!(level.getBlockEntity(at) instanceof StockpilePileBlockEntity be)) {
                if (level.getBlockState(at).is(pile.getBlock())) level.removeBlock(at, false);
                return 0;
            }
            be.pack(stack, moved);
        }
        return moved;
    }
}
