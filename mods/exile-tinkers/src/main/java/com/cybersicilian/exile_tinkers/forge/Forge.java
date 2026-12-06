package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The forging step (#141; design doc "Forging that feels like blacksmithing" and the Materials tab's Smithing table):
 * heat an ingot in any fire on the heat ladder, lay it on an anvil, draw it out over the part's own sprite blow by
 * blow (#409), then quench steels; the wait before the quench sets the temper. The result is a Tinkers
 * part carrying a quality grade and a temper, which {@link ForgedTools} puts on the tool it is built into.
 *
 * <p>No menu anywhere: heat at a fire ({@link ForgeEvents}), strike the piece where it lies ({@link WorkpieceBlock}),
 * dunk it in water. The rules are {@code com.cybersicilian.exile.rules.forging} in {@code libs/exile-rules} (tested);
 * the numbers are data ({@link ForgeTable}). Kept in its own package: one call, {@link #register}.
 */
public final class Forge {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);

    public static final Supplier<DataComponentType<Heat>> HEAT = COMPONENTS.registerComponentType("heat",
            b -> b.persistent(Heat.CODEC).networkSynchronized(Heat.STREAM));
    public static final Supplier<DataComponentType<Work>> WORK = COMPONENTS.registerComponentType("work",
            b -> b.persistent(Work.CODEC).networkSynchronized(Work.STREAM));
    public static final Supplier<DataComponentType<Forged>> FORGED = COMPONENTS.registerComponentType("forged",
            b -> b.persistent(Forged.CODEC).networkSynchronized(Forged.STREAM));
    /** A whittled or carved part's pixels: the holes and splinters it shows ({@link Carved}). */
    public static final Supplier<DataComponentType<Carved>> CARVED = COMPONENTS.registerComponentType("carved",
            b -> b.persistent(Carved.CODEC).networkSynchronized(Carved.STREAM));
    /** A hand-assembled tool's carved parts' marks, by part index, so the tool shows them too. */
    public static final Supplier<DataComponentType<Carved.Parts>> PART_MARKS = COMPONENTS.registerComponentType(
            "part_marks", b -> b.persistent(Carved.Parts.CODEC).networkSynchronized(Carved.Parts.STREAM));

    /** What strikes the piece: Tinkers' hammers, the warhammer, and at Act 0 a hammerstone. */
    public static final TagKey<Item> HAMMERS = TagKey.create(Registries.ITEM, ExileTinkers.id("forging/hammers"));

    /** A piece of metal lying on an anvil, being worked. Never an item. */
    public static final DeferredBlock<WorkpieceBlock> WORKPIECE = BLOCKS.registerBlock("workpiece",
            WorkpieceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.3F)
                    .sound(SoundType.METAL).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY)
                    .lightLevel(state -> state.getValue(WorkpieceBlock.GLOWING) ? 7 : 0));
    public static final Supplier<BlockEntityType<WorkpieceBlockEntity>> WORKPIECE_ENTITY =
            BLOCK_ENTITIES.register("workpiece",
                    () -> BlockEntityType.Builder.of(WorkpieceBlockEntity::new, WORKPIECE.get()).build(null));

    /**
     * The Act 1 anvil, forging tier 1 (#2410): the pack's own, standing in for the vanilla anvil, which is retired.
     * It forges only; repair, renaming and combining are at the Tinkers worktable.
     */
    public static final DeferredBlock<SteelAnvilBlock> IRON_ANVIL = BLOCKS.registerBlock("iron_anvil",
            SteelAnvilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F).sound(SoundType.ANVIL).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> IRON_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(IRON_ANVIL);

    /** The Act 4 anvil, needed to work steel (Materials tab). Made like the vanilla anvil, from steel. */
    public static final DeferredBlock<SteelAnvilBlock> STEEL_ANVIL = BLOCKS.registerBlock("steel_anvil",
            SteelAnvilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F).sound(SoundType.ANVIL).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> STEEL_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(STEEL_ANVIL);

    private static final ResourceKey<CreativeModeTab> TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ExileTinkers.id("main"));

    private Forge() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Forge::fillTab);
        NeoForge.EVENT_BUS.addListener(Forge::addReloadListener);
        NeoForge.EVENT_BUS.register(ForgeEvents.class);
        NeoForge.EVENT_BUS.register(ForgedTools.class);
    }

    private static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new ForgeTable());
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(TAB)) {
            event.accept(IRON_ANVIL_ITEM.get());
            event.accept(STEEL_ANVIL_ITEM.get());
        }
    }
}
