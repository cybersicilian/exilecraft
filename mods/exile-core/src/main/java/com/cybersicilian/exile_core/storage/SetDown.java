package com.cybersicilian.exile_core.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Setting a brew down (design bible: Storage, skeuomorphic first): sneak-use a bottle in {@code #exile_core:racks/brews}
 * on the top of a block and it stands there, as {@link StorageRegistry#SET_DOWN_BREWS}; sneak-use another on the group
 * and it joins, up to four. A plain use on the group adds one too (sneaking only gets past the block below). The check
 * runs on both sides so the client neither drinks the bottle nor swings twice; only the server changes the world.
 */
public final class SetDown {
    private SetDown() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        ItemStack held = e.getItemStack();
        if (!player.isSecondaryUseActive() || held.isEmpty() || !held.is(StorageRegistry.rackTag("brews"))) return;
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        GearRackBlock group = StorageRegistry.SET_DOWN_BREWS.get();
        BlockState at = level.getBlockState(pos);
        if (at.is(group)) {
            if (level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
                int place = GearRackBlock.aimed(at, pos, e.getHitVec().getLocation(), group.kind());
                if (!level.isClientSide() && group.put(box, place, held, player) > 0) clink(level, pos);
            }
            done(e);
            return;
        }
        if (e.getFace() != Direction.UP) return;
        BlockPlaceContext ctx = new BlockPlaceContext(player, e.getHand(), held, e.getHitVec());
        BlockPos to = ctx.getClickedPos();
        BlockState state = group.getStateForPlacement(ctx);
        if (!ctx.canPlace() || state == null || !state.canSurvive(level, to) || !level.mayInteract(player, to)) return;
        if (!level.isClientSide()) {
            level.setBlock(to, state, net.minecraft.world.level.block.Block.UPDATE_ALL);
            if (level.getBlockEntity(to) instanceof StorageBoxBlockEntity box) {
                group.put(box, GearRackBlock.aimed(state, to, e.getHitVec().getLocation(), group.kind()), held, player);
            }
            clink(level, to);
        }
        done(e);
    }

    private static void clink(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.7f, 1.4f);
    }

    private static void done(PlayerInteractEvent.RightClickBlock e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
    }
}
