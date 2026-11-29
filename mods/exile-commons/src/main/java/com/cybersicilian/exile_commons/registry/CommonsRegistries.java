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
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCommons.MOD_ID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCommons.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCommons.MOD_ID);
    public static final DeferredBlock<Block> CHARTER = BLOCKS.registerSimpleBlock("charter",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD));
    public static final DeferredItem<CharterItem> CHARTER_ITEM = ITEMS.register("charter",
            () -> new CharterItem(CHARTER.get(), new Item.Properties()));
    public static final DeferredBlock<TownLedgerBlock> TOWN_LEDGER = BLOCKS.registerBlock("town_ledger",
            TownLedgerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD));
    public static final DeferredItem<BlockItem> TOWN_LEDGER_ITEM = ITEMS.registerSimpleBlockItem(TOWN_LEDGER);

    public static final DeferredBlock<TradePostBlock> TRADE_POST = BLOCKS.registerBlock("trade_post", TradePostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD));
    public static final DeferredItem<BlockItem> TRADE_POST_ITEM = ITEMS.registerSimpleBlockItem(TRADE_POST);
    public static final Supplier<BlockEntityType<TradePostBlockEntity>> TRADE_POST_ENTITY = BLOCK_ENTITIES.register("trade_post",
            () -> BlockEntityType.Builder.of(TradePostBlockEntity::new, TRADE_POST.get()).build(null));

    // 100 of a coin make one of the next, so a stack of 100 is the most you'd ever hold of one kind.
    public static final DeferredItem<CoinItem> COPPER_COIN = ITEMS.register("copper_coin",
            () -> new CoinItem(Coins.Kind.COPPER, new Item.Properties().stacksTo(100)));
    public static final DeferredItem<CoinItem> SILVER_COIN = ITEMS.register("silver_coin",
            () -> new CoinItem(Coins.Kind.SILVER, new Item.Properties().stacksTo(100)));
    public static final DeferredItem<CoinItem> GOLD_COIN = ITEMS.register("gold_coin",
            () -> new CoinItem(Coins.Kind.GOLD, new Item.Properties().stacksTo(100).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<CoinItem> PLATINUM_COIN = ITEMS.register("platinum_coin",
            () -> new CoinItem(Coins.Kind.PLATINUM, new Item.Properties().stacksTo(100).rarity(Rarity.RARE)));

    // Coin piles: a coin set down on a block (Create Deco's coin stacks, merged into the pack's four coins).
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> COPPER_COIN_PILE = pile("copper", Coins.Kind.COPPER, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> SILVER_COIN_PILE = pile("silver", Coins.Kind.SILVER, MapColor.METAL);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> GOLD_COIN_PILE = pile("gold", Coins.Kind.GOLD, MapColor.GOLD);
    public static final DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> PLATINUM_COIN_PILE = pile("platinum", Coins.Kind.PLATINUM, MapColor.DIAMOND);

    public static final DeferredItem<OutpostDeedItem> OUTPOST_DEED = ITEMS.register("outpost_deed",
            () -> new OutpostDeedItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    private CommonsRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
    }

    public static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRADE_POST_ENTITY.get(), (post, side) -> post.items());
    }

    private static DeferredBlock<com.cybersicilian.exile_commons.world.CoinPileBlock> pile(String metal, Coins.Kind kind, MapColor color) {
        return BLOCKS.registerBlock(metal + "_coin_pile", p -> new com.cybersicilian.exile_commons.world.CoinPileBlock(kind, p),
                BlockBehaviour.Properties.of().mapColor(color).strength(0.3f).sound(SoundType.CHAIN).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    }

    public static com.cybersicilian.exile_commons.world.CoinPileBlock pile(Coins.Kind kind) {
        return switch (kind) {
            case COPPER -> COPPER_COIN_PILE.get();
            case SILVER -> SILVER_COIN_PILE.get();
            case GOLD -> GOLD_COIN_PILE.get();
            case PLATINUM -> PLATINUM_COIN_PILE.get();
        };
    }

    public static CoinItem coin(Coins.Kind kind) {
        return switch (kind) {
            case COPPER -> COPPER_COIN.get();
            case SILVER -> SILVER_COIN.get();
            case GOLD -> GOLD_COIN.get();
            case PLATINUM -> PLATINUM_COIN.get();
        };
    }

    public static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(CHARTER_ITEM.get());
            event.accept(TOWN_LEDGER_ITEM.get());
            event.accept(TRADE_POST_ITEM.get());
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(COPPER_COIN.get());
            event.accept(SILVER_COIN.get());
            event.accept(GOLD_COIN.get());
            event.accept(PLATINUM_COIN.get());
            event.accept(OUTPOST_DEED.get());
        }
    }
}
