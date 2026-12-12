package com.hbm.ntm.nuke;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 5b (#3400, part of #2527): the two fission devices on the crater engine, their cores, the arming key and the
 * mushroom cloud. Upstream {@code bomb/NukeBoy} (Little Boy) and {@code NukeMan} (Fat Man); Alex's Caves' nuclear bomb
 * merges into the gun-type (Ian, 2026-12-07).
 */
public final class NukeRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HbmNtm.MODID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HbmNtm.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    private static BlockBehaviour.Properties casing() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(10f, 1200f).sound(SoundType.NETHERITE_BLOCK)
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> s.getValue(NukeBlock.ARMED) ? 15 : 0);
    }

    public static final DeferredBlock<NukeBlock> GUN_TYPE = device("nuke_gun_type", NukeKind.GUN_TYPE);
    public static final DeferredBlock<NukeBlock> IMPLOSION = device("nuke_implosion", NukeKind.IMPLOSION);
    public static final DeferredBlock<NukeBlock> THERMONUCLEAR = device("nuke_thermonuclear", NukeKind.THERMONUCLEAR);

    /** The gun-type's core: weapons-grade uranium in two parts, fired together down a barrel. */
    public static final DeferredItem<Item> HEU_SLUG = item(ITEMS.registerSimpleItem("heu_slug", new Item.Properties().stacksTo(1)));
    /** Polonium-210 on beryllium: the burst of neutrons that starts an implosion core. */
    public static final DeferredItem<Item> POBE_INITIATOR = item(ITEMS.registerSimpleItem("pobe_initiator", new Item.Properties().stacksTo(16)));
    /** The implosion bomb's core: a plutonium pit round its initiator, wrapped in shaped charges. */
    public static final DeferredItem<Item> PLUTONIUM_PIT = item(ITEMS.registerSimpleItem("plutonium_pit", new Item.Properties().stacksTo(1)));
    /** The thermonuclear device's staged core: a fission primary beside deuterium-tritium fuel (slice 8, #2530). */
    public static final DeferredItem<Item> THERMONUCLEAR_CORE = item(ITEMS.registerSimpleItem("thermonuclear_core", new Item.Properties().stacksTo(1)));
    /** The second of arming's two steps; turned back, it disarms a device still counting down. */
    public static final DeferredItem<Item> ARMING_KEY = item(ITEMS.registerSimpleItem("arming_key", new Item.Properties().stacksTo(1)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NukeDevice>> DEVICE_BE = BLOCK_ENTITIES.register("nuke_device",
            () -> BlockEntityType.Builder.of(NukeDevice::new, GUN_TYPE.get(), IMPLOSION.get(), THERMONUCLEAR.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<MushroomCloud>> MUSHROOM_CLOUD = ENTITIES.register("mushroom_cloud",
            () -> EntityType.Builder.<MushroomCloud>of(MushroomCloud::new, MobCategory.MISC).sized(1f, 1f)
                    .clientTrackingRange(32).updateInterval(20).noSave().fireImmune().build("mushroom_cloud"));

    private NukeRegistry() {}

    private static DeferredBlock<NukeBlock> device(String id, NukeKind kind) {
        DeferredBlock<NukeBlock> block = BLOCKS.registerBlock(id, p -> new NukeBlock(p, kind), casing());
        TAB_ITEMS.add(ITEMS.registerSimpleBlockItem(id, block));
        return block;
    }

    private static <I extends Item> DeferredItem<I> item(DeferredItem<I> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    /** The core a {@code kind} device takes. */
    static Item core(NukeKind kind) {
        return switch (kind) {
            case GUN_TYPE -> HEU_SLUG.get();
            case IMPLOSION -> PLUTONIUM_PIT.get();
            case THERMONUCLEAR -> THERMONUCLEAR_CORE.get();
        };
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(NukeRegistry::tab);
        Craters.init();
        StrikeGlow.init(modBus);   // the sky tint past the cloud's tracking range (#3412)
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
