package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Tapping a living rubber tree (#7, #812): the rubber tree is a Dynamic Trees species, and its tap points are Dynamic
 * Trees pods on the thick trunk ({@code exile_core:latex_tap}, in {@code #exile_wilderness:latex_taps}). A pod fills
 * over its ages and shows the latex drip when full; a bowl held to a full one takes a bowl of latex and empties it, as a
 * weeping {@link RubberLogBlock} does. Anything else does nothing, so a tap never gives latex without a bowl.
 *
 * <p>Read through the pod's own {@code age} property, so this needs no Dynamic Trees classes.
 */
public final class RubberTapping {
    public static final TagKey<Block> LATEX_TAPS = TagKey.create(Registries.BLOCK, ExileWilderness.id("latex_taps"));

    private RubberTapping() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (!state.is(LATEX_TAPS)) {
            return;
        }
        event.setCanceled(true);
        IntegerProperty age = age(state);
        ItemStack held = event.getItemStack();
        if (age == null || !held.is(Items.BOWL) || state.getValue(age) < age.getPossibleValues().stream().max(Integer::compare).orElse(0)) {
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }
        if (!level.isClientSide) {
            event.getEntity().setItemInHand(event.getHand(),
                    ItemUtils.createFilledResult(held, event.getEntity(), new ItemStack(WildOres.LATEX.get())));
            level.setBlock(event.getPos(), state.setValue(age, 0), Block.UPDATE_ALL);
            level.playSound(null, event.getPos(), SoundEvents.HONEY_DRINK, SoundSource.BLOCKS, 0.8F, 1.2F);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static IntegerProperty age(BlockState state) {
        Property<?> p = state.getBlock().getStateDefinition().getProperty("age");
        return p instanceof IntegerProperty i ? i : null;
    }
}
