package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mine.client.DeepMineClient;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The deep mine (#321; docs/inspiration/2026-11-29-games-and-mods.md, Part 1 idea 3): firedamp and blackdamp gather
 * in unventilated workings as they are dug ({@link MineGas}, {@link GasPockets}), a naked flame sets firedamp off,
 * moving air from the open sky or a turning fan sweeps them out ({@link Ventilation}), a caged canary falls quiet in
 * bad air ({@link Canaries}), the Davy lamp's flame shows which damp it is ({@link DavyLampItem}), and a wide roof
 * with no timber prop may come down ({@link CaveIns}). Everything is read when a block is mined or a flame is set,
 * never on a tick. Numbers in {@code exile/deep_mine/*.json} ({@link MineAirData}); which blocks count, in the tags
 * below. ExileCore calls {@link #init} once.
 */
public final class DeepMine {
    private DeepMine() {}

    /** Seams that hold firedamp: coal and sulphur. */
    public static final TagKey<Block> SEAMS = blockTag("firedamp_seams");
    /** Naked flames that set firedamp off when lit: torches, fire, campfires, candles, open lanterns. */
    public static final TagKey<Block> FLAMES = blockTag("naked_flames");
    /** The same flames carried in hand. */
    public static final TagKey<Item> HELD_FLAMES = TagKey.create(Registries.ITEM, id("naked_flames"));
    /** Timber props that hold a roof up: logs and wooden posts. */
    public static final TagKey<Block> PROPS = blockTag("mine_props");
    /** Fans that move a working's air while they turn. */
    public static final TagKey<Block> FANS = blockTag("mine_fans");
    /** Roof rock that can come down. */
    public static final TagKey<Block> ROOFS = blockTag("cave_in_roofs");
    /** Birds a cage carries down as a warning. */
    public static final TagKey<EntityType<?>> CANARIES = TagKey.create(Registries.ENTITY_TYPE, id("mine_canaries"));

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** The Davy lamp's flame as last seen ({@link com.cybersicilian.exile.rules.world.MineAir.Flame} ordinal), synced. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FLAME =
            COMPONENTS.registerComponentType("davy_flame", b -> b.persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredItem<DavyLampItem> DAVY_LAMP =
            ITEMS.registerItem("davy_lamp", DavyLampItem::new, new Item.Properties().stacksTo(1));

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(DAVY_LAMP);
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(DeepMineGameTest.class));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(MineAirData.INSTANCE));
        NeoForge.EVENT_BUS.register(new MineGas());
        if (FMLEnvironment.dist == Dist.CLIENT) DeepMineClient.init(modBus);
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    private static TagKey<Block> blockTag(String path) { return TagKey.create(Registries.BLOCK, id(path)); }
}
