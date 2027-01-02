package com.cybersicilian.exile_commons.registry;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.world.CoinItem;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import com.cybersicilian.exile_commons.world.CharterItem;
import com.cybersicilian.exile_commons.world.TownLedgerBlock;
import com.cybersicilian.exile_commons.world.TradePostBlock;
import com.cybersicilian.exile_commons.world.TradePostBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.function.Supplier;
import com.cybersicilian.exile_commons.world.OutpostDeedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CommonsRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileCommons.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<TownspersonEntity>> TOWNSPERSON = ENTITIES.register("townsperson",
            () -> EntityType.Builder.<TownspersonEntity>of(TownspersonEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileCommons.MOD_ID + ":townsperson"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_commons.world.CoinShot>> COIN_SHOT =
            ENTITIES.register("coin_shot", () -> EntityType.Builder.<com.cybersicilian.exile_commons.world.CoinShot>of(
                    com.cybersicilian.exile_commons.world.CoinShot::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(ExileCommons.MOD_ID + ":coin_shot"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_commons.world.AsphaltPaver>> PAVER =
            ENTITIES.register("asphalt_paver", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_commons.world.AsphaltPaver::new, MobCategory.MISC)
                    .sized(2.6f, 1.55f).clientTrackingRange(10).updateInterval(1).build(ExileCommons.MOD_ID + ":asphalt_paver"));
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCommons.MOD_ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCommons.MOD_ID);
    /** Whose face a face item shows (#2146). */
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>,
            net.minecraft.core.component.DataComponentType<com.cybersicilian.exile_commons.look.FolkFace>> FOLK_FACE =
            COMPONENTS.registerComponentType("folk_face", b -> b.persistent(com.cybersicilian.exile_commons.look.FolkFace.CODEC)
                    .networkSynchronized(com.cybersicilian.exile_commons.look.FolkFace.STREAM_CODEC));
    /** A person's face, for the pictures on world boards (the census board's rows); shown, never had. */
    public static final DeferredItem<Item> FOLK_FACE_ITEM = ITEMS.register("folk_face", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCommons.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCommons.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.storage.loot.entries.LootPoolEntryType> LOOT_ENTRIES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, ExileCommons.MOD_ID);
    /** {@code exile_commons:coins}: money in a loot table by worth in copper, paid as the fewest coins. */
    public static final Supplier<net.minecraft.world.level.storage.loot.entries.LootPoolEntryType> COIN_LOOT =
            LOOT_ENTRIES.register("coins", () -> new net.minecraft.world.level.storage.loot.entries.LootPoolEntryType(
                    com.cybersicilian.exile_commons.world.CoinLoot.CODEC));
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CharterBlock> CHARTER = BLOCKS.registerBlock("charter",
            com.cybersicilian.exile_commons.world.CharterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<CharterItem> CHARTER_ITEM = ITEMS.register("charter",
            () -> new CharterItem(CHARTER.get(), new Item.Properties()));
    public static final DeferredBlock<TownLedgerBlock> TOWN_LEDGER = BLOCKS.registerBlock("town_ledger",
            TownLedgerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> TOWN_LEDGER_ITEM = ITEMS.registerSimpleBlockItem(TOWN_LEDGER);
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_core.part.FixtureBlockEntity>> TOWN_LEDGER_ENTITY =
            BLOCK_ENTITIES.register("town_ledger", () -> BlockEntityType.Builder.<com.cybersicilian.exile_core.part.FixtureBlockEntity>of(
                    (pos, state) -> new com.cybersicilian.exile_core.part.FixtureBlockEntity(CommonsRegistries.TOWN_LEDGER_ENTITY.get(), pos, state, 2),
                    TOWN_LEDGER.get()).build(null));

    public static final DeferredBlock<com.cybersicilian.exile_commons.world.MarketStallBlock> MARKET_STALL = shop("market_stall", com.cybersicilian.exile_commons.economy.ShopRank.STALL);
    public static final DeferredItem<BlockItem> MARKET_STALL_ITEM = ITEMS.registerSimpleBlockItem(MARKET_STALL);
    /** The other sizes a trader's shop comes in ({@code economy/ShopRank}): smaller than a stall, and bigger. */
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.MarketStallBlock> CELLAR_COUNTER = shop("cellar_counter", com.cybersicilian.exile_commons.economy.ShopRank.CELLAR);
    public static final DeferredItem<BlockItem> CELLAR_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(CELLAR_COUNTER);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.MarketStallBlock> SHOP_COUNTER = shop("shop_counter", com.cybersicilian.exile_commons.economy.ShopRank.SHOP);
    public static final DeferredItem<BlockItem> SHOP_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(SHOP_COUNTER);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.MarketStallBlock> EMPORIUM_COUNTER = shop("emporium_counter", com.cybersicilian.exile_commons.economy.ShopRank.EMPORIUM);
    public static final DeferredItem<BlockItem> EMPORIUM_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(EMPORIUM_COUNTER);

    private static DeferredBlock<com.cybersicilian.exile_commons.world.MarketStallBlock> shop(String name, com.cybersicilian.exile_commons.economy.ShopRank rank) {
        boolean stone = rank == com.cybersicilian.exile_commons.economy.ShopRank.EMPORIUM;
        return BLOCKS.registerBlock(name, p -> new com.cybersicilian.exile_commons.world.MarketStallBlock(rank, p),
                BlockBehaviour.Properties.of().mapColor(stone ? MapColor.STONE : MapColor.WOOD).strength(2.5f)
                        .sound(stone ? SoundType.STONE : SoundType.WOOD).noOcclusion());
    }

    public static final Supplier<BlockEntityType<com.cybersicilian.exile_commons.world.MarketStallBlockEntity>> MARKET_STALL_ENTITY =
            BLOCK_ENTITIES.register("market_stall", () -> BlockEntityType.Builder.of(com.cybersicilian.exile_commons.world.MarketStallBlockEntity::new,
                    MARKET_STALL.get(), CELLAR_COUNTER.get(), SHOP_COUNTER.get(), EMPORIUM_COUNTER.get()).build(null));

    /** The market board at the town square: today's prices chalked on a slate (#2123). */
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.MarketBoardBlock> MARKET_BOARD = BLOCKS.registerBlock("market_board",
            com.cybersicilian.exile_commons.world.MarketBoardBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> MARKET_BOARD_ITEM = ITEMS.registerSimpleBlockItem(MARKET_BOARD);

    public static final DeferredBlock<TradePostBlock> TRADE_POST =BLOCKS.registerBlock("trade_post", TradePostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> TRADE_POST_ITEM = ITEMS.registerSimpleBlockItem(TRADE_POST);
    public static final Supplier<BlockEntityType<TradePostBlockEntity>> TRADE_POST_ENTITY = BLOCK_ENTITIES.register("trade_post",
            () -> BlockEntityType.Builder.of(TradePostBlockEntity::new, TRADE_POST.get()).build(null));

    // The money (Ian, 2026-12-01): four gems sealed in glass beads, not metal coins. 100 of a bead make one of the
    // next, so a stack of 100 is the most you'd ever hold of one kind. The code keeps the word "coin" for the money.
    public static final DeferredItem<CoinItem> GARNET_BEAD = ITEMS.register("garnet_bead",
            () -> new CoinItem(Coins.Kind.GARNET, new Item.Properties().stacksTo(100)));
    public static final DeferredItem<CoinItem> TOPAZ_BEAD = ITEMS.register("topaz_bead",
            () -> new CoinItem(Coins.Kind.TOPAZ, new Item.Properties().stacksTo(100)));
    public static final DeferredItem<CoinItem> SAPPHIRE_BEAD = ITEMS.register("sapphire_bead",
            () -> new CoinItem(Coins.Kind.SAPPHIRE, new Item.Properties().stacksTo(100).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<CoinItem> DIAMOND_BEAD = ITEMS.register("diamond_bead",
            () -> new CoinItem(Coins.Kind.DIAMOND, new Item.Properties().stacksTo(100).rarity(Rarity.RARE)));

    // Bead piles: beads set down on a block (Create Deco's coin stacks, merged into the pack's four kinds). They glow.
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> GARNET_BEAD_PILE = pile("garnet_bead_pile", Coins.Kind.GARNET, MapColor.COLOR_RED);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> TOPAZ_BEAD_PILE = pile("topaz_bead_pile", Coins.Kind.TOPAZ, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> SAPPHIRE_BEAD_PILE = pile("sapphire_bead_pile", Coins.Kind.SAPPHIRE, MapColor.LAPIS);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> DIAMOND_BEAD_PILE = pile("diamond_bead_pile", Coins.Kind.DIAMOND, MapColor.DIAMOND);

    static {
        // Saves from before keep their money: each coin becomes the bead of the same worth (and the platinum coin,
        // the diamond chip's name before 2026-11-29, the diamond bead).
        String[][] renamed = {{"copper_coin", "garnet_bead"}, {"silver_coin", "topaz_bead"}, {"gold_coin", "sapphire_bead"},
                {"diamond_chip", "diamond_bead"}, {"platinum_coin", "diamond_bead"}};
        for (String[] r : renamed) {
            ITEMS.addAlias(ExileCommons.id(r[0]), ExileCommons.id(r[1]));
            BLOCKS.addAlias(ExileCommons.id(r[0] + "_pile"), ExileCommons.id(r[1] + "_pile"));
        }
    }

    public static final DeferredItem<com.cybersicilian.exile_commons.world.CoinCannonItem> COIN_CANNON = ITEMS.register("coin_cannon",
            () -> new com.cybersicilian.exile_commons.world.CoinCannonItem(new Item.Properties().stacksTo(1).durability(1024)
                    .rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<OutpostDeedItem> OUTPOST_DEED = ITEMS.register("outpost_deed",
            () -> new OutpostDeedItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** A forged paper, made out to one town and shown to its guard (#1501, law/Forgery). */
    public static final DeferredItem<com.cybersicilian.exile_commons.law.Forgery.PaperItem> FORGED_PAPER = ITEMS.register("forged_paper",
            () -> new com.cybersicilian.exile_commons.law.Forgery.PaperItem(new Item.Properties().stacksTo(1)));

    /** The road tamper: turns the ground it is used on into road of the material you carry, one tile a use (#1465). */
    public static final DeferredItem<com.cybersicilian.exile_commons.world.RoadTamperItem> ROAD_TAMPER = ITEMS.register("road_tamper",
            () -> new com.cybersicilian.exile_commons.world.RoadTamperItem(new Item.Properties().stacksTo(1).durability(250)));

    public static final DeferredItem<com.cybersicilian.exile_commons.world.PaverItem> ASPHALT_PAVER = ITEMS.register("asphalt_paver",
            () -> new com.cybersicilian.exile_commons.world.PaverItem(new Item.Properties().stacksTo(1)));

    private CommonsRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ENTITIES.register(modBus);
        LOOT_ENTRIES.register(modBus);
    }

    public static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRADE_POST_ENTITY.get(), (post, side) -> post.items());
    }


    private static DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> pile(String name, Coins.Kind kind, MapColor color) {
        return BLOCKS.registerBlock(name, p -> new com.cybersicilian.exile_commons.world.CoinPileBlock(kind, p),
                BlockBehaviour.Properties.of().mapColor(color).strength(0.3f).sound(SoundType.SMALL_AMETHYST_BUD).noOcclusion()
                        .lightLevel(s -> com.cybersicilian.exile_commons.world.CoinPileBlock.light(s))
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    }

    public static com.cybersicilian.exile_commons.world.CoinPileBlock pile(Coins.Kind kind) {
        return switch (kind) {
            case GARNET -> GARNET_BEAD_PILE.get();
            case TOPAZ -> TOPAZ_BEAD_PILE.get();
            case SAPPHIRE -> SAPPHIRE_BEAD_PILE.get();
            case DIAMOND -> DIAMOND_BEAD_PILE.get();
        };
    }

    public static CoinItem coin(Coins.Kind kind) {
        return switch (kind) {
            case GARNET -> GARNET_BEAD.get();
            case TOPAZ -> TOPAZ_BEAD.get();
            case SAPPHIRE -> SAPPHIRE_BEAD.get();
            case DIAMOND -> DIAMOND_BEAD.get();
        };
    }

    public static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(CHARTER_ITEM.get());
            event.accept(TOWN_LEDGER_ITEM.get());
            event.accept(TRADE_POST_ITEM.get());
            event.accept(CELLAR_COUNTER_ITEM.get());
            event.accept(MARKET_STALL_ITEM.get());
            event.accept(SHOP_COUNTER_ITEM.get());
            event.accept(EMPORIUM_COUNTER_ITEM.get());
            event.accept(MARKET_BOARD_ITEM.get());
        }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(COIN_CANNON.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ROAD_TAMPER.get());
            event.accept(ASPHALT_PAVER.get());
            event.accept(FORGED_PAPER.get());
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(GARNET_BEAD.get());
            event.accept(TOPAZ_BEAD.get());
            event.accept(SAPPHIRE_BEAD.get());
            event.accept(DIAMOND_BEAD.get());
            event.accept(OUTPOST_DEED.get());
        }
    }
}
