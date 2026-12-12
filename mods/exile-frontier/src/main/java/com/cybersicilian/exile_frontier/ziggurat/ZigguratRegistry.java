package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Scintillant Sands' and the ziggurat's blocks, glint particle and dune feature (docs/ziggurat.md). Their own
 * registers, so the Frontier's main registry stays as it is.
 */
public final class ZigguratRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileFrontier.MOD_ID);

    /** A twinkle of light: the sand's glitter, the Sands' air, the seals and wards. */
    public static final Supplier<SimpleParticleType> GLINT = PARTICLES.register("glint", () -> new SimpleParticleType(false));

    public static final DeferredBlock<ScintillantSandBlock> SCINTILLANT_SAND = BLOCKS.registerBlock("scintillant_sand",
            ScintillantSandBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                    .strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<GlimmerCrystalBlock> GLIMMER_CRYSTAL = BLOCKS.registerBlock("glimmer_crystal",
            GlimmerCrystalBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).forceSolidOn()
                    .noOcclusion().strength(1.5F).sound(SoundType.AMETHYST_CLUSTER).lightLevel(s -> 8)
                    .pushReaction(PushReaction.DESTROY));
    /** Glyph stone over a sealed stair and the shut gate: unbreakable, it crumbles when the floor is cleared. */
    public static final DeferredBlock<GlintBlock> ZIGGURAT_SEAL = BLOCKS.registerBlock("ziggurat_seal",
            GlintBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(-1.0F, 3_600_000.0F)
                    .noLootTable().lightLevel(s -> 9).sound(SoundType.STONE).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<EgressStoneBlock> EGRESS_STONE = BLOCKS.registerBlock("egress_stone",
            EgressStoneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(-1.0F, 3_600_000.0F)
                    .noLootTable().lightLevel(s -> s.getValue(EgressStoneBlock.LIT) ? 13 : 3).sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<WardBlock> ZIGGURAT_WARD = BLOCKS.registerBlock("ziggurat_ward",
            WardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3_600_000.0F)
                    .noLootTable().noOcclusion().lightLevel(s -> 10).sound(SoundType.AMETHYST)
                    .pushReaction(PushReaction.BLOCK));

    /** The puzzle trial's glyphs; breakable stone once the ziggurat is spent, protected while it stands. */
    public static final DeferredBlock<TrialBlocks.GlyphTile> GLYPH_TILE = BLOCKS.registerBlock("glyph_tile",
            TrialBlocks.GlyphTile::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6.0F)
                    .noLootTable().lightLevel(s -> s.getValue(TrialBlocks.GlyphTile.LIT) ? 10 : 2).sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK));
    // Sinking sand glows faintly, so on the dark floors (where nothing can be placed) the unlit stones stand out.
    public static final DeferredBlock<TrialBlocks.SinkingSand> SINKING_SAND = BLOCKS.registerBlock("sinking_sand",
            TrialBlocks.SinkingSand::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.5F)
                    .noLootTable().forceSolidOn().lightLevel(s -> 3).sound(SoundType.SAND).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<TrialBlocks.TrialPlate> TRIAL_PLATE = BLOCKS.registerBlock("trial_plate",
            TrialBlocks.TrialPlate::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6.0F)
                    .noLootTable().noOcclusion().lightLevel(s -> 12).sound(SoundType.STONE).pushReaction(PushReaction.BLOCK));

    public static final DeferredItem<BlockItem> SCINTILLANT_SAND_ITEM = ITEMS.registerSimpleBlockItem(SCINTILLANT_SAND);
    public static final DeferredItem<BlockItem> GLIMMER_CRYSTAL_ITEM = ITEMS.registerSimpleBlockItem(GLIMMER_CRYSTAL);
    // Structure blocks have items only for builders in creative; they never drop.
    public static final DeferredItem<BlockItem> ZIGGURAT_SEAL_ITEM = ITEMS.registerSimpleBlockItem(ZIGGURAT_SEAL);
    public static final DeferredItem<BlockItem> EGRESS_STONE_ITEM = ITEMS.registerSimpleBlockItem(EGRESS_STONE);
    public static final DeferredItem<BlockItem> ZIGGURAT_WARD_ITEM = ITEMS.registerSimpleBlockItem(ZIGGURAT_WARD);
    public static final DeferredItem<BlockItem> GLYPH_TILE_ITEM = ITEMS.registerSimpleBlockItem(GLYPH_TILE);
    public static final DeferredItem<BlockItem> SINKING_SAND_ITEM = ITEMS.registerSimpleBlockItem(SINKING_SAND);
    public static final DeferredItem<BlockItem> TRIAL_PLATE_ITEM = ITEMS.registerSimpleBlockItem(TRIAL_PLATE);

    public static final Supplier<DuneFeature> DUNE_SEA = FEATURES.register("dune_sea",
            () -> new DuneFeature(NoneFeatureConfiguration.CODEC));

    /** The ziggurat's game-bus listeners, registered by the mod's constructor. */
    public static final List<Class<?>> EVENTS = List.of(ZigguratBuilder.class, ZigguratSites.class, ZigguratRuns.class,
            ZigguratWards.class, ZigguratMonsters.class, ZigguratProtection.class, ZigguratCommands.class);

    private ZigguratRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        PARTICLES.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(ZigguratRegistry::tab);
        ZigguratStrikeGround.init();   // unclimbed ziggurats stand in a nuke's crater (#3401)
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) {
            List<DeferredItem<? extends Item>> items = List.of(SCINTILLANT_SAND_ITEM, GLIMMER_CRYSTAL_ITEM);
            items.forEach(i -> event.accept(i.get()));
        }
    }
}
