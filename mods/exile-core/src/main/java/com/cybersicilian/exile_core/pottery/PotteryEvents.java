package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The in-world starts of pottery, on things that aren't ours: sneak-use a clay ball on a flat top to lay clay for
 * forming; sneak-use a piece that fires (an unfired pot, a clay ball) on a floor to set it in a pit kiln, or into
 * the kiln it is on; light the top log of a sealed log pile to start a charcoal pit. Each check runs on both sides
 * from tags and block state, so the client agrees and doesn't place the item itself.
 */
public final class PotteryEvents {
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        ItemStack held = e.getItemStack();
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        Direction face = e.getFace();
        if (held.isEmpty() || face == null) return;
        BlockState clicked = level.getBlockState(pos);

        // lighting a charcoal pit through its top log (not sneaking: it's the igniter's own use). The sealed-pile
        // check needs the world, so it runs on the server; the client lets the use through and gets the result.
        // A bow drill isn't caught here: its own draw lights the pile (KilnHearths, #2551).
        if (!player.isShiftKeyDown() && face == Direction.UP && held.is(PotteryRegistry.IGNITERS) && !KilnHearths.drill(held)
                && clicked.is(PotteryRegistry.CHARCOAL_LOGS) && level.getBlockState(pos.above()).canBeReplaced()) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp && CharcoalPitBlockEntity.tryLight(level, pos, sp)) {
                Beats.beat(sp, WorkBeat.LIGHT, "pottery");
                if (held.isDamageableItem()) held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(e.getHand()));
                else if (!held.is(Items.TORCH) && !player.getAbilities().instabuild) held.shrink(1);
                cancel(e);
            }
            return;
        }

        if (!player.isShiftKeyDown()) return;
        boolean clay = held.is(PotteryRegistry.CLAY);
        boolean firable = held.is(PotteryRegistry.FIRABLE);
        // into a kiln already set: anything a pit fires (sand, cobblestone...), not only the pottery tag
        if (clicked.getBlock() instanceof PitKilnBlock && (firable || KilnRecipes.firable(level, held, false))) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PitKilnBlockEntity kiln) {
                kiln.addPiece(sp, held);
            }
            cancel(e);
            return;
        }
        if (!clay && !firable) return;
        if (face != Direction.UP || clicked.getBlock() instanceof ClayFormingBlock) return;
        BlockPos at = pos.above();
        if (!level.getBlockState(at).canBeReplaced() || !clicked.isFaceSturdy(level, pos, Direction.UP)) return;

        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            if (clay) {
                level.setBlock(at, PotteryRegistry.CLAY_FORMING.get().defaultBlockState(), Block.UPDATE_ALL);
                if (level.getBlockEntity(at) instanceof ClayFormingBlockEntity be) {
                    be.start();
                    if (!sp.getAbilities().instabuild) held.shrink(1);
                    be.cycle(sp, true);
                    be.cycle(sp, false); // says which form is up first
                }
                level.playSound(null, at, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
            } else if (PotteryTables.firing(held) != null) {
                BlockState kilnState = PotteryRegistry.PIT_KILN.get().defaultBlockState();
                level.setBlock(at, kilnState, Block.UPDATE_ALL);
                // set by code inside a cancelled use, so no place event: say it here (Landfall's Clay node waits on it)
                com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "place", kilnState, at);
                if (level.getBlockEntity(at) instanceof PitKilnBlockEntity kiln) kiln.addPiece(sp, held);
                level.playSound(null, at, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
            }
        }
        cancel(e);
    }

    private static void cancel(PlayerInteractEvent.RightClickBlock e) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
