package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Reaches' items (#2284; docs/progression/acts/act-10-reaches.md § Prismium and the Starlit Lens): Prismium, the
 * Long Noon's exotic (its ore, raw and alloyed), the Starlit Lens, Act 10's signature (synthesis), and the four raw
 * rifts (#2377). Registered on
 * {@link RegisterEvent} so {@code ExileFrontier} needs no line for them.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ReachRegistry {
    public static final DeferredHolder<Block, Block> PRISMIUM_ORE = DeferredHolder.create(Registries.BLOCK, id("prismium_ore"));
    public static final DeferredHolder<Block, Block> PRISMIUM_BLOCK = DeferredHolder.create(Registries.BLOCK, id("prismium_block"));
    public static final DeferredHolder<Block, Block> PYRRHIUM_ORE = DeferredHolder.create(Registries.BLOCK, id("pyrrhium_ore"));
    public static final DeferredHolder<Block, Block> FULGURIUM_ORE = DeferredHolder.create(Registries.BLOCK, id("fulgurium_ore"));
    public static final DeferredHolder<Block, Block> TENSIUM_ORE = DeferredHolder.create(Registries.BLOCK, id("tensium_ore"));
    public static final DeferredHolder<Item, Item> RAW_PRISMIUM = DeferredHolder.create(Registries.ITEM, id("raw_prismium"));
    public static final DeferredHolder<Item, Item> PRISMIUM_INGOT = DeferredHolder.create(Registries.ITEM, id("prismium_ingot"));
    public static final DeferredHolder<Item, Item> PRISMIUM_NUGGET = DeferredHolder.create(Registries.ITEM, id("prismium_nugget"));
    public static final DeferredHolder<Item, Item> PRISMIUM_BLOCK_ITEM = DeferredHolder.create(Registries.ITEM, id("prismium_block"));
    public static final DeferredHolder<Item, Item> RAW_FULGURIUM = DeferredHolder.create(Registries.ITEM, id("raw_fulgurium"));
    public static final DeferredHolder<Item, Item> FULGURIUM_INGOT = DeferredHolder.create(Registries.ITEM, id("fulgurium_ingot"));
    public static final DeferredHolder<Item, Item> FULGURIUM_NUGGET = DeferredHolder.create(Registries.ITEM, id("fulgurium_nugget"));
    public static final DeferredHolder<Item, Item> RAW_TENSIUM = DeferredHolder.create(Registries.ITEM, id("raw_tensium"));
    public static final DeferredHolder<Item, Item> TENSIUM_INGOT = DeferredHolder.create(Registries.ITEM, id("tensium_ingot"));
    public static final DeferredHolder<Item, Item> TENSIUM_NUGGET = DeferredHolder.create(Registries.ITEM, id("tensium_nugget"));
    public static final DeferredHolder<Item, Item> STARLIT_LENS = DeferredHolder.create(Registries.ITEM, id("starlit_lens"));
    /** One raw rift a Reach ({@link RiftBlock}, #2377): {@code exile_frontier:<reach>_rift}, in {@code #exile_frontier:rifts/<reach>}. */
    private static final java.util.Map<Reach, DeferredHolder<Block, Block>> RIFTS = new java.util.EnumMap<>(Reach.class);

    static {
        for (Reach r : Reach.values()) RIFTS.put(r, DeferredHolder.create(Registries.BLOCK, id(r.id + "_rift")));
    }

    private ReachRegistry() {}

    /** The raw rift that leads to this Reach. */
    public static Block rift(Reach reach) { return RIFTS.get(reach).get(); }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, path); }

    @SubscribeEvent
    public static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, h -> {
            h.register(id("prismium_ore"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST).lightLevel(s -> 3)));
            h.register(id("prismium_block"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));
            h.register(id("pyrrhium_ore"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.BASALT).lightLevel(s -> 7)));
            h.register(id("fulgurium_ore"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER).lightLevel(s -> 5)));
            h.register(id("tensium_ore"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER).lightLevel(s -> 4)));
            for (Reach r : Reach.values()) {
                h.register(id(r.id + "_rift"), new RiftBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3_600_000.0F).noLootTable().noCollission()
                        .noOcclusion().randomTicks().lightLevel(s -> 12).sound(SoundType.AMETHYST)
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
            }
        });
        e.register(Registries.ITEM, h -> {
            h.register(id("prismium_ore"), new BlockItem(PRISMIUM_ORE.get(), new Item.Properties()));
            h.register(id("prismium_block"), new BlockItem(PRISMIUM_BLOCK.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("pyrrhium_ore"), new BlockItem(PYRRHIUM_ORE.get(), new Item.Properties().fireResistant()));
            h.register(id("fulgurium_ore"), new BlockItem(FULGURIUM_ORE.get(), new Item.Properties()));
            h.register(id("tensium_ore"), new BlockItem(TENSIUM_ORE.get(), new Item.Properties()));
            h.register(id("raw_prismium"), new Item(new Item.Properties()));
            h.register(id("prismium_ingot"), new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("prismium_nugget"), new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("raw_fulgurium"), new Item(new Item.Properties()));
            h.register(id("fulgurium_ingot"), new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("fulgurium_nugget"), new Item(new Item.Properties()));
            h.register(id("raw_tensium"), new Item(new Item.Properties()));
            h.register(id("tensium_ingot"), new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("tensium_nugget"), new Item(new Item.Properties()));
            h.register(id("starlit_lens"), new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        });
    }

    @SubscribeEvent
    public static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(PRISMIUM_NUGGET.get());
        else if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) e.accept(PRISMIUM_BLOCK_ITEM.get());
    }
}
