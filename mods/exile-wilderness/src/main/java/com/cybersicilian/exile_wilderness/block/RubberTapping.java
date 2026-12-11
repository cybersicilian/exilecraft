package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Tapping a living rubber tree (#7, #812): the rubber tree is a Dynamic Trees species, and its tap points are Dynamic
 * Trees pods on the thick trunk ({@code exile_core:latex_tap}, in {@code #exile_wilderness:latex_taps}). A pod fills
 * over its ages and shows the latex drip when full; a bowl held to a full one takes a bowl of latex and empties it, as a
 * weeping {@link RubberLogBlock} does. Anything else does nothing, so a tap never gives latex without a bowl.
 *
 * <p>Wild maples tap the same way (#1311): their Dynamic Trees pods ({@code exile_core:maple_sap_tap}, in
 * {@code #exile_wilderness:sap_taps}) fill with sap, and a glass bottle at a full one takes Autumnity's sap bottle, the
 * wild source the sappy maple logs were before maples became Dynamic Trees.
 *
 * <p>Wild pines tap the same way (#3267): their Dynamic Trees pods ({@code exile_core:pine_resin_tap}, in
 * {@code #exile_wilderness:resin_taps}) fill with amber resin, gathered by hand or with a glass bottle.
 *
 * <p>Read through the pod's own {@code age} property, so this needs no Dynamic Trees classes.
 */
public final class RubberTapping {
    public static final TagKey<Block> LATEX_TAPS = TagKey.create(Registries.BLOCK, ExileWilderness.id("latex_taps"));
    public static final TagKey<Block> SAP_TAPS = TagKey.create(Registries.BLOCK, ExileWilderness.id("sap_taps"));
    public static final TagKey<Block> RESIN_TAPS = TagKey.create(Registries.BLOCK, ExileWilderness.id("resin_taps"));
    private static final ResourceLocation SAP_BOTTLE = ResourceLocation.fromNamespaceAndPath("autumnity", "sap_bottle");

    /**
     * A kind of tap: its pods, what is held to a full one, whether an empty hand also works (without consuming a
     * container), and what that gives (an empty stack when absent).
     */
    public record Tap(TagKey<Block> pods, Item container, boolean handOk, Supplier<ItemStack> yield) {
        public Tap(TagKey<Block> pods, Item container, Supplier<ItemStack> yield) {
            this(pods, container, false, yield);
        }
    }

    public static final List<Tap> TAPS = List.of(
            new Tap(LATEX_TAPS, Items.BOWL, () -> new ItemStack(WildOres.LATEX.get())),
            new Tap(SAP_TAPS, Items.GLASS_BOTTLE, () -> BuiltInRegistries.ITEM.getOptional(SAP_BOTTLE)
                    .map(ItemStack::new).orElse(ItemStack.EMPTY)),
            new Tap(RESIN_TAPS, Items.GLASS_BOTTLE, true, () -> new ItemStack(RingBlocks.PINE_RESIN.get())));

    private RubberTapping() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        Tap tap = TAPS.stream().filter(t -> state.is(t.pods())).findFirst().orElse(null);
        if (tap == null) {
            return;
        }
        event.setCanceled(true);
        IntegerProperty age = age(state);
        ItemStack held = event.getItemStack();
        ItemStack yield = tap.yield().get();
        boolean containerMatch = held.is(tap.container());
        boolean handMatch = tap.handOk() && held.isEmpty();
        if (age == null || yield.isEmpty() || (!containerMatch && !handMatch)
                || state.getValue(age) < age.getPossibleValues().stream().max(Integer::compare).orElse(0)) {
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }
        if (!level.isClientSide) {
            if (tap.handOk()) {
                if (handMatch) {
                    event.getEntity().setItemInHand(event.getHand(), yield);
                } else if (!event.getEntity().getInventory().add(yield)) {
                    event.getEntity().drop(yield, false);
                }
            } else {
                event.getEntity().setItemInHand(event.getHand(), ItemUtils.createFilledResult(held, event.getEntity(), yield));
            }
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
