package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.heat.ItemHeat;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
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

    /** What holds hot metal safely in the other hand ({@link Tongs}, #2851): the tongs, and any added by data. */
    public static final TagKey<Item> TONGS_TAG = TagKey.create(Registries.ITEM, ExileTinkers.id("forging/tongs"));
    /** Smith's tongs: in the other hand, a glowing piece does not burn you (#2851). */
    public static final DeferredItem<Item> TONGS = ITEMS.registerSimpleItem("tongs", new Item.Properties().stacksTo(1));

    /** A piece of metal lying on an anvil, being worked. Never an item. */
    public static final DeferredBlock<WorkpieceBlock> WORKPIECE = BLOCKS.registerBlock("workpiece",
            WorkpieceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.3F)
                    .sound(SoundType.METAL).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY)
                    .lightLevel(state -> state.getValue(WorkpieceBlock.GLOWING) ? 7 : 0));
    public static final Supplier<BlockEntityType<WorkpieceBlockEntity>> WORKPIECE_ENTITY =
            BLOCK_ENTITIES.register("workpiece",
                    () -> BlockEntityType.Builder.of(WorkpieceBlockEntity::new, WORKPIECE.get()).build(null));

    /**
     * Retired (Ian's card, 2026-12-06): the pack's anvil is Tinkers' anvil, named and tiered by its metal
     * ({@link AnvilMetal}); an iron one is this. Kept registered so placed ones still forge at tier 1, but no recipe
     * makes it and it is hidden.
     */
    public static final DeferredBlock<SteelAnvilBlock> IRON_ANVIL = BLOCKS.registerBlock("iron_anvil",
            SteelAnvilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F).sound(SoundType.ANVIL).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> IRON_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(IRON_ANVIL);

    /** Retired like {@link #IRON_ANVIL}: a steel Anvil is this. Placed ones still forge at tier 2. */
    public static final DeferredBlock<SteelAnvilBlock> STEEL_ANVIL = BLOCKS.registerBlock("steel_anvil",
            SteelAnvilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F).sound(SoundType.ANVIL).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> STEEL_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(STEEL_ANVIL);

    private Forge() {
    }

    public static void register(IEventBus modBus) {
        OffhandUse.register("exile_core.ledger.offhand.tongs",
                Tongs::holds);
        WorkshopShapes.register(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(Forge::addReloadListener);
        NeoForge.EVENT_BUS.register(ForgeEvents.class);
        NeoForge.EVENT_BUS.register(HammerHits.class);
        NeoForge.EVENT_BUS.register(Tongs.class);   // glowing metal burns a bare hand (#2851)
        NeoForge.EVENT_BUS.register(HotMetal.class);   // hot metal dropped in a bath quenches (#300)
        NeoForge.EVENT_BUS.register(ForgedTools.class);
        PressedParts.register();   // Create's press makes known parts from hot blanks (#303)
        ItemHeat.register(Heat::of);   // the forge's heat, read by Core (only steel-mesh belts carry hot metal, #2617)
    }

    private static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new ForgeTable());
    }
}
