package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.progress.CreativeSections;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Geothermal vents (#1118; docs/progression/design-calls-factory-games.md row 5): Satisfactory's geothermal generator
 * on a geyser, as a fixed site. Vents are placed by worldgen (data/exile_core/worldgen, the Nether everywhere and the
 * deep dark from the Outlands ring out), a few to a region, and can't be moved; a {@link VentCapBlock vent cap} on one
 * heats a Create boiler with no fuel. Create's boiler and steam engine stay the one steam road (rule 1); the vent only
 * replaces the burner, so the power still comes out as rotation and goes to FE through the alternator.
 */
public final class GeothermalVents {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** What a cap draws heat from: Exile Core's vent, and any vent a later pack or mod adds to the tag. */
    public static final TagKey<Block> VENTS = BlockTags.create(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "geothermal_vents"));

    public static final DeferredBlock<GeothermalVentBlock> VENT = BLOCKS.registerBlock("geothermal_vent", GeothermalVentBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(-1.0f, 3_600_000f).noLootTable().isValidSpawn((s, l, p, e) -> false)
                    .pushReaction(PushReaction.BLOCK).sound(SoundType.BASALT).lightLevel(s -> 6));
    public static final DeferredItem<BlockItem> VENT_ITEM = ITEMS.registerSimpleBlockItem(VENT);

    public static final DeferredBlock<VentCapBlock> CAP = BLOCKS.registerBlock("vent_cap", VentCapBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> CAP_ITEM = ITEMS.registerSimpleBlockItem(CAP);

    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    public static final Supplier<BlockEntityType<VentCapBlockEntity>> CAP_BE = BLOCK_ENTITIES.register("vent_cap",
            () -> BlockEntityType.Builder.of(VentCapBlockEntity::new, CAP.get()).build(null));

    private GeothermalVents() {}

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER) e.accept(CAP_ITEM);
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) e.accept(VENT_ITEM);
        });
    }
}
