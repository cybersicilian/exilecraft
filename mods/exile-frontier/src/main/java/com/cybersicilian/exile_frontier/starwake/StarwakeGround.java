package com.cybersicilian.exile_frontier.starwake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The Starwake (#2288; docs/progression/eldritch-end.md): Act 8's alien counter-biome spreading from Second Starfall
 * craters after the Ender Dragon's fall. Uses the outside palette (bruised violet, bone white, oil-slick iridescence,
 * cold glowing cyan), spreads on random block ticks through the same contact rules as the Dissonance
 * ({@link StarwakeSpread}), overwrites Dissonance blocks on contact, stops under {@link #SPREAD}, and can be steered
 * back by the Harmonizer ({@link com.cybersicilian.exile_frontier.dissonance.Harmonizers#tune}).
 */
public final class StarwakeGround {
    private StarwakeGround() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /**
     * Chance in 100 that a random tick of a Starwake block converts one exposed neighbour it touches (0 stops the
     * spread). Slightly quicker than the Dissonance's base rate so the Starwake wins ground where the two fronts meet.
     */
    public static final GameRules.Key<GameRules.IntegerValue> SPREAD = GameRules.register("exileStarwakeSpread",
            GameRules.Category.UPDATES, GameRules.IntegerValue.create(10));

    /** The Starwake block healthy or Dissonant ground turns into where the Starwake touches it. */
    public static final DataMapType<Block, Block> WAKES_TO = DataMapType.builder(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "wakes_to"), Registries.BLOCK,
            BuiltInRegistries.BLOCK.byNameCodec()).build();

    /** Blocks that hold back the Starwake front (includes {@code #exile_frontier:holds_tune}). */
    public static final TagKey<Block> HOLDS_STARWAKE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "holds_starwake"));

    /** Starwake ground blocks (shared with {@code exile_core} for Starborn spawns and the Harmonizer). */
    public static final TagKey<Block> STARWAKE_GROUND = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "starwake_ground"));

    /** Bruised-violet alien loam flecked with bone-white dust and oil-slick grains. */
    public static final DeferredBlock<StarwakeBlock> STARWAKE_LOAM = BLOCKS.registerBlock("starwake_loam",
            StarwakeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.7F)
                    .sound(SoundType.SCULK).randomTicks());

    /** Alien surface crust: bruised violet veined with bone-white ridges and cold glowing cyan pores. */
    public static final DeferredBlock<StarwakeBlock> STARWAKE_CRUST = BLOCKS.registerBlock("starwake_crust",
            StarwakeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_CYAN).strength(0.7F)
                    .sound(SoundType.SCULK).lightLevel(s -> 3).randomTicks());

    /** Oil-slick iridescent alien slate split by bone-white seams and cold glowing cyan veins. */
    public static final DeferredBlock<StarwakeBlock> STARWAKE_SLATE = BLOCKS.registerBlock("starwake_slate",
            StarwakeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.8F, 7.0F)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().lightLevel(s -> 4).randomTicks());

    /** Wrong-geometry branching bone-white and cold cyan filaments sprouting across the Starwake. */
    public static final DeferredBlock<StarwakeTendrilBlock> STARWAKE_TENDRIL = BLOCKS.registerBlock("starwake_tendril",
            StarwakeTendrilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).noCollission()
                    .instabreak().sound(SoundType.SCULK_VEIN).offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY).lightLevel(s -> 6));

    public static final DeferredItem<BlockItem> STARWAKE_LOAM_ITEM = ITEMS.registerSimpleBlockItem(STARWAKE_LOAM);
    public static final DeferredItem<BlockItem> STARWAKE_CRUST_ITEM = ITEMS.registerSimpleBlockItem(STARWAKE_CRUST);
    public static final DeferredItem<BlockItem> STARWAKE_SLATE_ITEM = ITEMS.registerSimpleBlockItem(STARWAKE_SLATE);
    public static final DeferredItem<BlockItem> STARWAKE_TENDRIL_ITEM = ITEMS.registerSimpleBlockItem(STARWAKE_TENDRIL);

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(StarwakeGround::tab);
        modBus.addListener(StarwakeGround::dataMaps);
    }

    private static void dataMaps(RegisterDataMapTypesEvent event) {
        event.register(WAKES_TO);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(STARWAKE_LOAM_ITEM.get());
        event.accept(STARWAKE_CRUST_ITEM.get());
        event.accept(STARWAKE_SLATE_ITEM.get());
        event.accept(STARWAKE_TENDRIL_ITEM.get());
    }
}
