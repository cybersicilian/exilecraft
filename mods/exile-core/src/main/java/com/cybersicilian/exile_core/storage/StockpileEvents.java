package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * Hands-on stockpile verbs. Use a stick on the top of a sturdy block (not sneaking) to plant it as a post, once the
 * block itself had its say; a sneak-use lays the stick to whittle instead (Exile Tinkers' {@code KnapEvents}). Use a
 * block on the same block standing in a stockpile (not sneaking) to pile it there, up to {@code per_cell} in the cell,
 * rather than setting it down next to it; a full pile lets the block be placed as usual. Sneak to place normally.
 */
public final class StockpileEvents {
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        ItemStack stack = e.getItemStack();
        Level level = e.getLevel();
        if (player.isShiftKeyDown() || !StorageRules.isPlaceable(stack)
                || !(stack.getItem() instanceof BlockItem bi) || bi.getBlock() instanceof EntityBlock) return;
        boolean piled = level instanceof ServerLevel sl ? pile(player, sl, e.getPos(), stack, bi.getBlock())
                // the client's guess from the posts it has loaded (#269): no ghost placement while the server piles
                : StockpileMirror.inStockpile(level, e.getPos())
                        && StockpileMirror.piles(level, e.getPos(), stack, bi.getBlock(), StockpileSizeTable.INSTANCE.perCell());
        if (piled) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Block interaction and ingredient use get first refusal. Crouch to place a passive dairy fitting or decoration. */
    @SubscribeEvent
    public void onHopperPlacement(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || !e.getItemStack().is(Items.HOPPER)) return;
        Player player = e.getPlayer();
        if (player == null || player.isSecondaryUseActive() || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        if (!e.getLevel().isClientSide()) player.displayClientMessage(Component.translatable("exile_core.hopper.place"), true);
        e.cancelWithResult(ItemInteractionResult.FAIL);
    }

    /** After the block has its say, pack loose goods inside a yard or plant a stick as a post outside it. */
    @SubscribeEvent
    public void onUseItemOnBlock(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) return;
        Player player = e.getPlayer();
        ItemStack stack = e.getItemStack();
        if (player == null || player.isSecondaryUseActive()) return;
        Level level = e.getLevel();
        if (StockpileCrates.deposit(player, level, e.getPos(), e.getFace(), stack)
                || (e.getFace() == Direction.UP && stack.is(Tags.Items.RODS_WOODEN) && plant(player, level, e.getPos(), stack))) {
            e.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide()));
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
            if (player instanceof ServerPlayer sp) ExileHints.fire(sp, "place", post, at);
        }
        return true;
    }

    /** Piles one more of {@code block} onto the cell at {@code pos}, if it is a stockpile cell holding that block. */
    private static boolean pile(Player player, ServerLevel level, BlockPos pos, ItemStack stack, Block block) {
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = data.containing(pos);
        if (area == null) return false;
        int per = data.perCell(area);   // a storehouse's interior has its own density (#16)
        if (!StockpileMirror.piles(level, pos, stack, block, per)) return false;
        if (level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile) {
            pile.add(1);
        } else {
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
}
