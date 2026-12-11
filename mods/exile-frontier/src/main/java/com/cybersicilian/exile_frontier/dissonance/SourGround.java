package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.AlchemyStock;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The Dissonance's ground (#3003; problems.json {@code dissonance-front}): sour soil, sour turf and sour stone, which
 * creep into the soil and stone they touch ({@link SourSpread}) under the {@link #SPREAD} game rule; the two things a
 * player sets against the front, bellbronze edging and a planted chime lily ({@link #HOLDS_TUNE}); and the biome's
 * two worldgen features, its ground ({@link SourGroundFeature}) and its heart hollows ({@link HeartHollowFeature}).
 * On registers of their own so the Frontier's main registry does not grow.
 *
 * <p>What healthy ground sours into is the {@code exile_frontier:sours_to} block data map
 * ({@code data/exile_frontier/data_maps/block/sours_to.json}); the way back is the Harmonizer's {@code tunes_to}
 * ({@link Harmonizers#TUNES_TO}). Both are data, so another mod's soil or stone joins the front by one line.
 */
public final class SourGround {
    private SourGround() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileFrontier.MOD_ID);

    /**
     * Chance in 100 that a random tick of a sour block sours one block it touches (0 stops the spread). The default, 8,
     * moves a front about a block every quarter hour of loaded time at the vanilla random tick speed.
     */
    public static final GameRules.Key<GameRules.IntegerValue> SPREAD = GameRules.register("exileDissonanceSpread",
            GameRules.Category.UPDATES, GameRules.IntegerValue.create(8));

    /** The block healthy ground sours into. */
    public static final DataMapType<Block, Block> SOURS_TO = DataMapType.builder(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "sours_to"), Registries.BLOCK,
            BuiltInRegistries.BLOCK.byNameCodec()).build();

    /** Blocks that keep the ground they touch in tune: the sour front cannot enter it. */
    public static final TagKey<Block> HOLDS_TUNE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "holds_tune"));

    public static final DeferredBlock<SourBlock> SOUR_SOIL = BLOCKS.registerBlock("sour_soil", SourBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.6F).sound(SoundType.ROOTED_DIRT)
                    .randomTicks());
    public static final DeferredBlock<SourBlock> SOUR_TURF = BLOCKS.registerBlock("sour_turf", SourBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_PURPLE).strength(0.6F).sound(SoundType.GRASS)
                    .randomTicks());
    /** The Dissonance's stone, chitin ink-violet (docs/bosses/03-splinter-matriarch.md § Palette). */
    public static final DeferredBlock<SourBlock> SOUR_STONE = BLOCKS.registerBlock("sour_stone", SourBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F).sound(SoundType.DEEPSLATE)
                    .requiresCorrectToolForDrops().randomTicks());
    /** The order's bell-metal kept tune; a line of it set in the ground still does (world-and-events.md thin spot 2). */
    public static final DeferredBlock<Block> BELLBRONZE_EDGING = BLOCKS.registerSimpleBlock("bellbronze_edging",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops());
    /** A chime lily set in the ground (the {@code exile_core:chime_lily} bulb, planted by hand); its ground holds. */
    public static final DeferredBlock<ChimeLilyBlock> CHIME_LILY_PLANT = BLOCKS.registerBlock("chime_lily_plant",
            p -> new ChimeLilyBlock(MobEffects.NIGHT_VISION, 5.0F, p), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().instabreak().sound(SoundType.AMETHYST_CLUSTER)
                    .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY).lightLevel(s -> 3));
    /** Shardglass crystal clusters growing on Dissonance ground and heart hollows (#3296): mine for Shardglass.
     * It hums and sheds lilac motes near a player ({@link ShardglassClusterBlock}). */
    public static final DeferredBlock<ShardglassClusterBlock> SHARDGLASS_CLUSTER =
            BLOCKS.registerBlock("shardglass_cluster",
                    p -> new ShardglassClusterBlock(7.0F, 3.0F, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).forceSolidOn().noOcclusion()
                            .strength(1.5F).sound(SoundType.AMETHYST_CLUSTER).requiresCorrectToolForDrops()
                            .lightLevel(s -> 5).pushReaction(PushReaction.DESTROY));

    public static final DeferredItem<BlockItem> SOUR_SOIL_ITEM = ITEMS.registerSimpleBlockItem(SOUR_SOIL);
    public static final DeferredItem<BlockItem> SOUR_TURF_ITEM = ITEMS.registerSimpleBlockItem(SOUR_TURF);
    public static final DeferredItem<BlockItem> SOUR_STONE_ITEM = ITEMS.registerSimpleBlockItem(SOUR_STONE);
    public static final DeferredItem<BlockItem> BELLBRONZE_EDGING_ITEM = ITEMS.registerSimpleBlockItem(BELLBRONZE_EDGING,
            new Item.Properties());
    public static final DeferredItem<BlockItem> SHARDGLASS_CLUSTER_ITEM = ITEMS.registerSimpleBlockItem(SHARDGLASS_CLUSTER);

    public static final Supplier<SourGroundFeature> SOUR_GROUND = FEATURES.register("sour_ground",
            () -> new SourGroundFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<HeartHollowFeature> HEART_HOLLOW = FEATURES.register("heart_hollow",
            () -> new HeartHollowFeature(NoneFeatureConfiguration.CODEC));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(SourGround::tab);
        modBus.addListener(SourGround::dataMaps);
        NeoForge.EVENT_BUS.addListener(SourGround::plantLily);
    }

    private static void dataMaps(RegisterDataMapTypesEvent event) {
        event.register(SOURS_TO);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SOUR_SOIL_ITEM.get());
        event.accept(SOUR_TURF_ITEM.get());
        event.accept(SOUR_STONE_ITEM.get());
        event.accept(BELLBRONZE_EDGING_ITEM.get());
        event.accept(SHARDGLASS_CLUSTER_ITEM.get());
    }

    /**
     * A chime lily bulb used on the top of soil plants it: the bulb stays one item ({@code exile_core:chime_lily}, the
     * alchemy reagent), and the planted lily gives it back when broken.
     */
    private static void plantLily(PlayerInteractEvent.RightClickBlock event) {
        ItemStack held = event.getItemStack();
        if (!held.is(AlchemyStock.CHIME_LILY.get()) || event.getFace() != Direction.UP) return;
        Level level = event.getLevel();
        BlockPos at = event.getPos().above();
        BlockState lily = CHIME_LILY_PLANT.get().defaultBlockState();
        if (!level.getBlockState(at).canBeReplaced() || !lily.canSurvive(level, at)) return;
        if (level instanceof ServerLevel server) {
            server.setBlock(at, lily, Block.UPDATE_ALL);
            server.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.2F);
            if (!event.getEntity().getAbilities().instabuild) held.shrink(1);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
