package com.cybersicilian.exile_tinkers.act0;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Stripping a log sheds a bark strip, for bark bindings. Any axe-strip of a block in {@code #minecraft:logs} counts:
 * vanilla axes, Tinkers tools with the stripping module (a bark binding has it), and modded logs such as Exile
 * Wilderness's, whose blocks answer {@code getToolModifiedState} themselves.
 *
 * <p>Bare hands peel a log too (Ian, 2026-11-30): use a log with an empty main hand, not sneaking (that is Carry
 * On's lift), and it strips as an axe would, through the same tool-modification event, so the strip is shed here
 * and a log that won't strip for an axe won't for a hand. The first strip makes the crafting mat (Exile Core), so the
 * stump comes from a verb on the tree rather than a recipe that collides with planks.
 *
 * <p>Listens at the lowest priority, after anything else that changes or cancels the strip. NeoForge fires the event
 * before asking the block, so when no listener set a result the block is asked here, simulated, whether it strips.
 */
public final class BarkStrips {
    private BarkStrips() {
    }

    public static void onToolModify(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || event.getItemAbility() != ItemAbilities.AXE_STRIP) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = event.getState();
        if (!state.is(BlockTags.LOGS)) {
            return;
        }
        BlockState result = event.getFinalState();
        if (result == state) {
            result = state.getBlock().getToolModifiedState(state, event.getContext(), ItemAbilities.AXE_STRIP, true);
        }
        if (result == null || result == state) {
            return; // already stripped, or not strippable
        }
        Block.popResourceFromFace(level, event.getPos(), event.getContext().getClickedFace(),
                new ItemStack(Act0.BARK_STRIP.get()));
    }

    /** Use a log bare-handed: peel it. */
    public static void onBareHand(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (!state.is(BlockTags.LOGS)) {
            return;
        }
        // Fingernails, not an axe: the block and the event are asked as for an axe's strip (a stand-in stack, never
        // given), since NeoForge only strips for an item that can perform AXE_STRIP.
        UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_AXE),
                event.getHitVec()) {};
        BlockState peeled = state.getToolModifiedState(context, ItemAbilities.AXE_STRIP, true);
        if (peeled == null || peeled == state) {
            return; // already bare, or a log nothing strips
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide) {
            return;
        }
        peeled = state.getToolModifiedState(context, ItemAbilities.AXE_STRIP, false); // sheds the strip (above)
        if (peeled == null || peeled == state) {
            return;
        }
        level.setBlock(event.getPos(), peeled, Block.UPDATE_ALL_IMMEDIATE);
        level.playSound(null, event.getPos(), SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.8F, 1.2F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, event.getPos(), GameEvent.Context.of(player, peeled));
    }
}
