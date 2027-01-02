package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.serialization.MapCodec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Rockhounding (#315; Ian, 2026-11-29): mineral specimens turn up now and then when stone or ore is broken by hand
 * with a pick (or peat with a shovel), by depth band and biome ({@link SpecimenTable}). Each is a small display block
 * that counts as decor in the room scanner (furniture/specimens.json), shows its mineral and formula like an ore, and
 * pays Mining XP the first time a player finds one. The gem itself (an emerald) stays its own item: a specimen is the rock you keep.
 */
public final class Specimens {
    private Specimens() {}

    /** The first specimens, a handful (not a catalogue). */
    public static final List<String> IDS = List.of("pyrite_cube", "quartz_point", "malachite", "geode_nodule", "fossil", "beryl_crystal",
            "rough_opal",    // wood opal from a petrified heart (#2063)
            "rough_jet");    // jet from a peat face, dug with a shovel (#1806)

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);
    public static final Map<String, DeferredBlock<SpecimenBlock>> SPECIMENS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> SPECIMEN_ITEMS = new LinkedHashMap<>();
    /** Citrine's rough (#1512): amethyst baked in a furnace or kiln, heat treatment as in life (recipe/rough_citrine). */
    public static final DeferredItem<Item> ROUGH_CITRINE = ITEMS.registerSimpleItem("rough_citrine");
    /** Outwash Plain rock flour (#3271): glacial silt washed from Outwash Plain gravel, polishing powder for gem cutting. */
    public static final DeferredItem<Item> ROCK_FLOUR = ITEMS.registerSimpleItem("rock_flour");

    static {
        for (String id : IDS) {
            DeferredBlock<SpecimenBlock> block = BLOCKS.registerBlock(id, SpecimenBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(0.4f).sound(SoundType.CALCITE).noOcclusion().pushReaction(PushReaction.DESTROY));
            SPECIMENS.put(id, block);
            SPECIMEN_ITEMS.put(id, ITEMS.registerSimpleBlockItem(block));
        }
        LOOT_MODIFIERS.register("specimens", () -> SpecimenModifier.CODEC);
    }

    /** Set by a GameTest: every fitting row finds its specimen. */
    static volatile boolean forceRoll;

    public static void forceRoll(boolean on) { forceRoll = on; }

    static boolean rolls(SpecimenTable.Row row, RandomSource random) { return forceRoll || random.nextDouble() < row.chance(); }

    /** A find: Mining XP the first time this player finds this specimen, nothing after. Returns the XP given. */
    public static long found(ServerPlayer player, SpecimenTable.Row row) {
        String key = "specimen:" + row.result();
        if (ExileXp.of(player).progress().seen(key)) return 0;
        ExileXp.of(player).progress().first(key);
        return row.xp() > 0 ? ExileXp.award(player, Skill.MINING, row.xp()) : 0;
    }

    public static void init(IEventBus modBus) {
        Assay.init(modBus);   // registers the assay kit into ITEMS first (#983)
        CrystalNests.init(modBus);   // gem pockets' crystal nests (#1513)
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
                SPECIMEN_ITEMS.values().forEach(i -> e.accept(i.get()));
                e.accept(ROUGH_CITRINE.get());
                e.accept(ROCK_FLOUR.get());
            }
            if (e.getTabKey() == CreativeSections.TRAVEL) e.accept(Assay.KIT.get());
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(SpecimenTable.INSTANCE));
    }
}
