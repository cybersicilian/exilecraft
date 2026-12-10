package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Thrummother's own registers (#2581, #2580), so the Frontier's main registry stays as it is: her curtain of bees,
 * the Royal Chamber's blocks ({@link ThrumChamberBlocks}), the Uncapping Knife and the chamber's and Hollow's features. The arena
 * blocks are in {@code exile_frontier:boss_arena}: unbreakable while she lives ({@link ThrumChamberEvents}).
 */
public final class ThrumRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE,
            ExileFrontier.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE,
            ExileFrontier.MOD_ID);

    /** A curtain's show: no hitbox, never saved (the queen raises hers again), seen across the chamber. */
    public static final Supplier<EntityType<ThrumCurtainEntity>> CURTAIN = ENTITIES.register("thrum_curtain",
            () -> EntityType.Builder.<ThrumCurtainEntity>of(ThrumCurtainEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().noSummon().fireImmune().clientTrackingRange(4).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":thrum_curtain"));

    /** A heat ball's body round its victim (#2651): takes hits, blocks nobody, never saved. */
    public static final Supplier<EntityType<ThrumHeatBallEntity>> HEAT_BALL = ENTITIES.register("thrum_heat_ball",
            () -> EntityType.Builder.<ThrumHeatBallEntity>of(ThrumHeatBallEntity::new, MobCategory.MISC)
                    .sized(ThrumHeatBallEntity.RADIUS * 2.0F, ThrumHeatBallEntity.RADIUS * 2.0F).noSave().noSummon()
                    .fireImmune().clientTrackingRange(4).updateInterval(1).build(ExileFrontier.MOD_ID + ":thrum_heat_ball"));

    // ---- the Royal Chamber (docs/bosses/04-thrummother.md § Summon and arena) ----

    private static BlockBehaviour.Properties wax(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(2.0F, 6.0F).sound(SoundType.HONEY_BLOCK);
    }

    /** Pale royal wax: the dance floor and the dial's floor. */
    public static final DeferredBlock<Block> ROYAL_WAX = BLOCKS.registerSimpleBlock("royal_wax", wax(MapColor.SAND));
    /** Royal wax the Swarming's honey has run over: slow as a honey block, and no jump. */
    public static final DeferredBlock<Block> HONEYED_WAX = BLOCKS.registerSimpleBlock("honeyed_wax",
            wax(MapColor.COLOR_ORANGE).speedFactor(0.4F).jumpFactor(0.5F));
    /** The dial's rings and spokes: glowing propolis, light 7, so the dial reads after the room dims. */
    public static final DeferredBlock<Block> GLOW_PROPOLIS = BLOCKS.registerSimpleBlock("glow_propolis",
            wax(MapColor.COLOR_BROWN).lightLevel(s -> 7));
    /** The chamber's walls, dome and pillars: old comb. */
    public static final DeferredBlock<Block> COMB_WALL = BLOCKS.registerSimpleBlock("comb_wall",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.5F, 6.0F).sound(SoundType.CORAL_BLOCK));
    /** The dome's lit cells: light 12, dimmed to 4 when the swarm covers them in the Swarming. */
    public static final DeferredBlock<ThrumChamberBlocks.CombLight> COMB_LIGHT = BLOCKS.registerBlock("comb_light",
            ThrumChamberBlocks.CombLight::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2.5F, 6.0F)
                    .sound(SoundType.CORAL_BLOCK).lightLevel(s -> s.getValue(ThrumChamberBlocks.CombLight.COVERED) ? 4 : 12));
    /** The door's soft wax: 40 ticks by hand, an honest exit; Hollow seals it. Drops nothing. */
    public static final DeferredBlock<Block> SOFT_WAX = BLOCKS.registerSimpleBlock("soft_wax",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.35F, 1.0F).sound(SoundType.HONEY_BLOCK)
                    .noLootTable().pushReaction(PushReaction.BLOCK));
    /** The Sealed Royal Comb in the north wall: only the knife opens it. */
    public static final DeferredBlock<ThrumChamberBlocks.SealedComb> SEALED_ROYAL_COMB = BLOCKS.registerBlock(
            "sealed_royal_comb", ThrumChamberBlocks.SealedComb::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD).strength(-1.0F, 3_600_000.0F).noLootTable().sound(SoundType.HONEY_BLOCK)
                    .lightLevel(s -> s.getValue(ThrumChamberBlocks.SealedComb.STAGE) > 0 ? 9 : 5)
                    .pushReaction(PushReaction.BLOCK));
    /** A wax censer: lit, it raises a smoke column that calms every bee but her. */
    public static final DeferredBlock<ThrumChamberBlocks.SmokePot> SMOKE_POT = BLOCKS.registerBlock("smoke_pot",
            ThrumChamberBlocks.SmokePot::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW)
                    .strength(2.0F, 6.0F).noOcclusion().sound(SoundType.DECORATED_POT)
                    .lightLevel(s -> s.getValue(ThrumChamberBlocks.SmokePot.LIT) ? 10 : 0).pushReaction(PushReaction.BLOCK));

    /** The arena's blocks, with items for builders in creative; they never drop in the fight. */
    private static final List<DeferredItem<BlockItem>> BLOCK_ITEMS = List.of(ITEMS.registerSimpleBlockItem(ROYAL_WAX),
            ITEMS.registerSimpleBlockItem(HONEYED_WAX), ITEMS.registerSimpleBlockItem(GLOW_PROPOLIS),
            ITEMS.registerSimpleBlockItem(COMB_WALL), ITEMS.registerSimpleBlockItem(COMB_LIGHT),
            ITEMS.registerSimpleBlockItem(SOFT_WAX), ITEMS.registerSimpleBlockItem(SEALED_ROYAL_COMB),
            ITEMS.registerSimpleBlockItem(SMOKE_POT));

    /** The summon: a brass sheet, a stick and a Starglass shard, used on the Sealed Royal Comb for 40 ticks. */
    public static final DeferredItem<UncappingKnifeItem> UNCAPPING_KNIFE = ITEMS.registerItem("uncapping_knife",
            UncappingKnifeItem::new, new Item.Properties().stacksTo(1));

    /** Her Dissonant drop (#2651): set in a Tinkers helmet it gives Piping (exile_tinkers:piping). */
    public static final DeferredItem<Item> QUEENS_PIPE = ITEMS.registerSimpleItem("queens_pipe",
            new Item.Properties().stacksTo(16));

    /** The Royal Chamber alone, at the ground ({@code /place feature exile_frontier:royal_chamber}); worlds get it in a Hollow. */
    public static final Supplier<RoyalChamberFeature> ROYAL_CHAMBER = FEATURES.register("royal_chamber",
            () -> new RoyalChamberFeature(NoneFeatureConfiguration.CODEC));
    /** The Waxen Hollow round its Royal Chamber, in jungles, the Verdigris Wilds and the Heathmoor (#53). */
    public static final Supplier<WaxenHollowFeature> WAXEN_HOLLOW = FEATURES.register("waxen_hollow",
            () -> new WaxenHollowFeature(WaxenHollowFeature.Config.CODEC));

    private ThrumRegistry() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(ThrumRegistry::tab);
        NeoForge.EVENT_BUS.register(ThrumChamberEvents.class); // the chamber's rules while she lives
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(UNCAPPING_KNIFE.get());
        event.accept(QUEENS_PIPE.get());
        BLOCK_ITEMS.forEach(i -> event.accept(i.get()));
    }
}
