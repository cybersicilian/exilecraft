package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hands-on stockpile verbs. Sneak-use a stick on the top of a sturdy block to plant it as a post. Use a block on the
 * same block standing in a stockpile (not sneaking) to pile it there, up to {@code per_cell} in the cell, rather than
 * setting it down next to it; a full pile lets the block be placed as usual. Sneak to place normally.
 */
public final class StockpileEvents {
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        ItemStack stack = e.getItemStack();
        Level level = e.getLevel();
        if (stack.isEmpty()) return;
        if (player.isShiftKeyDown() && stack.is(Tags.Items.RODS_WOODEN) && e.getFace() == Direction.UP) {
            if (plant(player, level, e.getPos(), stack)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
            }
            return;
        }
        if (!player.isShiftKeyDown() && !level.isClientSide() && level instanceof ServerLevel sl
                && stack.getItem() instanceof BlockItem bi && !(bi.getBlock() instanceof EntityBlock)) {
            if (pile(player, sl, e.getPos(), stack, bi.getBlock())) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    private static boolean plant(Player player, Level level, BlockPos clicked, ItemStack stack) {
        BlockPos at = clicked.above();
        BlockState post = StockpileRegistry.STICK_POST.get().defaultBlockState();
        if (!level.getBlockState(at).canBeReplaced() || !post.canSurvive(level, at)) return false;
        if (!level.isClientSide()) {
            level.setBlock(at, post, Block.UPDATE_ALL);
            SoundType s = post.getSoundType(level, at, player);
            level.playSound(null, at, s.getPlaceSound(), SoundSource.BLOCKS, (s.getVolume() + 1f) / 2f, s.getPitch() * 0.8f);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (player instanceof ServerPlayer sp) ExileHints.fire(sp, "place", post);
        }
        return true;
    }

    /** Piles one more of {@code block} onto the cell at {@code pos}, if it is a stockpile cell holding that block. */
    private static boolean pile(Player player, ServerLevel level, BlockPos pos, ItemStack stack, Block block) {
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = data.containing(pos);
        if (area == null) return false;
        int per = StockpileSizeTable.INSTANCE.perCell();
        BlockState here = level.getBlockState(pos);
        if (here.is(StockpileRegistry.PILE.get())) {
            if (!(level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile) || pile.item() != stack.getItem() || pile.count() >= per) return false;
            pile.add(1);
        } else {
            if (per < 2 || !here.is(block) || here.hasBlockEntity() || StockpileService.units(here) != 1) return false;
            level.setBlock(pos, StockpileRegistry.PILE.get().defaultBlockState(), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile)) return false;
            pile.set(stack.getItem(), 2);
        }
        SoundType s = block.defaultBlockState().getSoundType();
        level.playSound(null, pos, s.getPlaceSound(), SoundSource.BLOCKS, (s.getVolume() + 1f) / 2f, s.getPitch() * 0.8f);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        StockpileWatcher.schedule(level, StockpileData.block(area.stakeA()));
        return true;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { Ropes.forget(e.getEntity().getUUID()); }
}
