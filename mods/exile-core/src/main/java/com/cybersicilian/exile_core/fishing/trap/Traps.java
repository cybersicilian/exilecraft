package com.cybersicilian.exile_core.fishing.trap;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Set traps (Ian, 2026-12-18: "I would like traps, for fishing and for ground critters too"). Two one-block traps
 * beside the ones the pack has (docs/progression/families/fishing.md § Traps): the fish weir takes running water with
 * no bait, the crab trap takes shellfish, the fishing net rides a contraption.
 * <ul>
 *   <li>Fish pot ({@link FishPotBlock}): a wicker pot sunk in still water. It takes bait and lifts a fish for each
 *       piece it uses, from the chunk's trap stock.</li>
 *   <li>Box trap ({@link BoxTrapBlock}): a propped box on the ground. Baited, it draws the small ground critters near
 *       it, those that like the bait from farther, and drops on the first to walk in, which it holds alive for a net or an empty hand.</li>
 * </ul>
 */
public final class Traps {
    /** What a box trap takes as bait. */
    public static final TagKey<Item> BOX_BAIT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trap_bait"));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<FishPotBlock> FISH_POT = BLOCKS.registerBlock("fish_pot", FishPotBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f).sound(SoundType.BAMBOO).noOcclusion());
    public static final DeferredItem<BlockItem> FISH_POT_ITEM = ITEMS.registerSimpleBlockItem(FISH_POT);
    public static final Supplier<BlockEntityType<FishPotBlockEntity>> FISH_POT_BE = BLOCK_ENTITIES.register("fish_pot",
            () -> BlockEntityType.Builder.of(FishPotBlockEntity::new, FISH_POT.get()).build(null));

    public static final DeferredBlock<BoxTrapBlock> BOX_TRAP = BLOCKS.registerBlock("box_trap", BoxTrapBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> BOX_TRAP_ITEM = ITEMS.registerSimpleBlockItem(BOX_TRAP);
    public static final Supplier<BlockEntityType<BoxTrapBlockEntity>> BOX_TRAP_BE = BLOCK_ENTITIES.register("box_trap",
            () -> BlockEntityType.Builder.of(BoxTrapBlockEntity::new, BOX_TRAP.get()).build(null));

    private Traps() {}

    /** Whether a box trap takes {@code stack} as bait: the bait tag, or anything edible (a critter may like it). */
    public static boolean isBoxBait(net.minecraft.world.item.ItemStack stack) {
        return stack.is(BOX_BAIT) || stack.has(net.minecraft.core.component.DataComponents.FOOD);
    }

    /** Called once from {@code Tackle.init}. */
    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(TrapsGameTest.class));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.FARMING) {
                e.accept(FISH_POT_ITEM);
                e.accept(BOX_TRAP_ITEM);
            }
        });
    }
}
