package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Prism Choir's own registers (#3101, #3199): the Belfry's mirrors and the Facet Fall's shards (fight blocks: no
 * items, no drops), the tuning stone its summon is used on, the Mended Fork that calls it, and the tinted lens that
 * answers its Flare (#3454).
 */
public final class PrismRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** A Choir mirror: unbreakable while it stands, placed and taken away by the Belfry. */
    public static final DeferredBlock<ChoirMirrorBlock> CHOIR_MIRROR = BLOCKS.registerBlock("choir_mirror",
            ChoirMirrorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().sound(SoundType.AMETHYST).noOcclusion()
                    .lightLevel(s -> s.getValue(ChoirMirrorBlock.AT_HOME) ? 6 : 3).pushReaction(PushReaction.BLOCK));
    /** A fallen facet: blocks one beam and shatters, breaks at one hit, gone in 400 ticks (FightBlocks.Laid). */
    public static final DeferredBlock<Block> PRISM_SHARD = BLOCKS.registerSimpleBlock("prism_shard",
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instabreak().noLootTable()
                    .sound(SoundType.AMETHYST_CLUSTER).noOcclusion().lightLevel(s -> 5).pushReaction(PushReaction.DESTROY));
    public static final Supplier<BlockEntityType<ChoirMirrorBlockEntity>> CHOIR_MIRROR_ENTITY =
            BLOCK_ENTITIES.register("choir_mirror", () -> BlockEntityType.Builder.of(
                    ChoirMirrorBlockEntity::new, CHOIR_MIRROR.get()).build(null));

    /** The tuning stone at the Belfry's centre: the Mended Fork lodges in it. Set by the Long Noon's hall; never mined. */
    public static final DeferredBlock<TuningStoneBlock> TUNING_STONE = BLOCKS.registerBlock("tuning_stone",
            TuningStoneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().sound(SoundType.AMETHYST)
                    .lightLevel(s -> s.getValue(TuningStoneBlock.LODGED) ? 9 : 2).pushReaction(PushReaction.BLOCK));
    /** The tuning stone in the hand: for builders, in the Frontier's tab; survival never holds one. */
    public static final DeferredItem<BlockItem> TUNING_STONE_ITEM = ITEMS.registerSimpleBlockItem(TUNING_STONE);
    /** The Mended Fork: used on the tuning stone it calls the Prism Choir, and is spent only on a kill. */
    public static final DeferredItem<MendedForkItem> MENDED_FORK = ITEMS.registerItem("mended_fork", MendedForkItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** The tinted lens (#3454): set in a helmet, it keeps the Flare's wash off its wearer. */
    public static final DeferredItem<TintedLensItem> TINTED_LENS = ITEMS.registerItem("tinted_lens", TintedLensItem::new,
            new Item.Properties().stacksTo(16));

    private PrismRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(PrismRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(MENDED_FORK.get());
        event.accept(TINTED_LENS.get());
        event.accept(TUNING_STONE_ITEM.get());
    }
}
