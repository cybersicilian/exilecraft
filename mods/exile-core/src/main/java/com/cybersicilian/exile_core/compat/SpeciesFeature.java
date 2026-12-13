package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.invoke.MethodHandle;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The feature type {@code exile_core:species} (#1305): grows one named Dynamic Trees species where a structure or
 * feature asks for a tree, as Dynamic Trees' own world generation does (its JoCodes, rooty soil and all). Dynamic Trees'
 * {@code dynamictrees:tree} feature picks species from the biome database, so a structure that names its trees (Tinkers'
 * slime islands, {@code tconstruct:island}) had no way to name a living one.
 *
 * <pre>{"type": "exile_core:species", "config": {"species": "exile_core:greenheart", "radius": 4,
 *   "fallback": "tconstruct:earth_slime_tree"}}</pre>
 *
 * <p>{@code radius} (2 to 8, default 4) picks the JoCodes by crown size, as Dynamic Trees' Poisson disc radius does.
 * {@code spacing} (0 to 8, default 0: none) skips the tree when a Dynamic Trees branch stands within that many blocks
 * of its trunk (up to twice that above the ground): Dynamic Trees spaces its own trees by Poisson disc, and a feature
 * placed several times a chunk (the Undergarden's huge mushrooms, eight a cave layer) would otherwise grow them into
 * each other, where the static tree feature it replaces refused a crowded spot.
 * The tree roots in the block at the origin when the species accepts it as soil, else in the block below (a structure
 * marks the air above the ground). {@code fallback}, a configured feature, is placed instead only when Dynamic Trees is
 * absent or the species unknown, so Core still runs without it. Dynamic Trees is reached by name, like the rest of
 * Core's Dynamic Trees compat. The type is always registered, so data naming it loads with or without Dynamic Trees.
 */
public final class SpeciesFeature extends Feature<SpeciesFeature.Config> {
    public record Config(ResourceLocation species, int radius, int spacing, Optional<Holder<ConfiguredFeature<?, ?>>> fallback)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("species").forGetter(Config::species),
                Codec.intRange(2, 8).optionalFieldOf("radius", 4).forGetter(Config::radius),
                Codec.intRange(0, 8).optionalFieldOf("spacing", 0).forGetter(Config::spacing),
                ConfiguredFeature.CODEC.optionalFieldOf("fallback").forGetter(Config::fallback)).apply(i, Config::new));
    }

    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileCore.MODID);
    public static final DeferredHolder<Feature<?>, SpeciesFeature> SPECIES = FEATURES.register("species", SpeciesFeature::new);

    private SpeciesFeature() {
        super(Config.CODEC);
    }

    /** Called once from {@link ExileCompat#init}, whether or not Dynamic Trees is loaded. */
    static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config c = context.config();
        if (crowded(context.level(), context.origin(), c.spacing())) return false;
        // Dynamic Trees grows a tree as world generation, setting its leaves without telling clients (flag 16). In a
        // live level (a /place feature, a function) clients would see bare branches until the chunk is resent (#3443).
        Resend resend = context.level() instanceof ServerLevel live ? Resend.around(live, context.origin(), c.radius()) : null;
        Optional<Boolean> grown = Dt.generate(context.level(), c.species(), context.origin(), c.radius());
        if (resend != null) resend.send();
        if (grown.isPresent()) return grown.get();
        return c.fallback().map(f -> f.value().place(context.level(), context.chunkGenerator(), context.random(),
                context.origin())).orElse(false);
    }

    /**
     * The blocks around a tree before it grows, so that clients are told whatever growing changed. The box covers
     * Dynamic Trees' leaf map: the crown radius plus a margin for the leaf cluster each way from the trunk, and well
     * above its 32-high map. Unloaded positions are skipped, so the snapshot never loads a chunk. Chunk generation
     * (a {@code WorldGenRegion}) never comes here: its chunk is sent whole later.
     */
    record Resend(ServerLevel level, BoundingBox box, BlockState[] before) {
        static final int MARGIN = 8;
        static final int ABOVE = 64;

        static Resend around(ServerLevel level, BlockPos origin, int radius) {
            int r = radius + MARGIN;
            BoundingBox box = new BoundingBox(origin.getX() - r, origin.getY() - 2, origin.getZ() - r,
                    origin.getX() + r, origin.getY() + ABOVE, origin.getZ() + r);
            BlockState[] before = new BlockState[box.getXSpan() * box.getYSpan() * box.getZSpan()];
            int i = 0;
            for (BlockPos p : positions(box)) before[i++] = level.isLoaded(p) ? level.getBlockState(p) : null;
            return new Resend(level, box, before);
        }

        /** Marks every loaded position whose block changed since the snapshot for the next section update packet. */
        void send() {
            int i = 0;
            for (BlockPos p : positions(box)) {
                BlockState was = before[i++];
                if (was != null && level.getBlockState(p) != was) level.getChunkSource().blockChanged(p.immutable());
            }
        }

        private static Iterable<BlockPos> positions(BoundingBox b) {
            return BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        }
    }

    /** A Dynamic Trees branch within {@code spacing} blocks across and twice that above {@code origin}. */
    static boolean crowded(WorldGenLevel level, BlockPos origin, int spacing) {
        if (spacing <= 0) return false;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = 0; y <= 2 * spacing; y++) {
            for (int x = -spacing; x <= spacing; x++) {
                for (int z = -spacing; z <= spacing; z++) {
                    if (level.getBlockState(at.setWithOffset(origin, x, y, z)).is(DynamicTreesCompat.BRANCHES)) return true;
                }
            }
        }
        return false;
    }

    /** Dynamic Trees 1.7.2 by name: empty when it is absent, or the species is not one of its registered species. */
    private static final class Dt {
        private static final String SPECIES = "com.dtteam.dynamictrees.tree.species.Species";
        private static final String CONTEXT = "com.dtteam.dynamictrees.worldgen.DynamicTreeGenerationContext";
        private static final String LEVEL = "com.dtteam.dynamictrees.api.worldgen.LevelContext";
        private static final MethodHandle FIND = ByName.method(SPECIES, "findSpecies", true, SPECIES, ResourceLocation.class);
        private static final MethodHandle VALID = ByName.method(SPECIES, "isValid", false, boolean.class);
        private static final MethodHandle SOIL = ByName.method(SPECIES, "isAcceptableSoilForWorldgen", false, boolean.class,
                LevelAccessor.class, BlockPos.class, BlockState.class);
        private static final MethodHandle GENERATE = ByName.method(SPECIES, "generate", false, boolean.class, CONTEXT);
        private static final MethodHandle LEVEL_CONTEXT = ByName.method(LEVEL, "create", true, LEVEL, LevelAccessor.class);
        private static final MethodHandle NEW_CONTEXT = ByName.constructor(CONTEXT, LEVEL, SPECIES, BlockPos.class,
                BlockPos.MutableBlockPos.class, Holder.class, Direction.class, int.class, boolean.class);
        private static boolean warned;

        static Optional<Boolean> generate(WorldGenLevel level, ResourceLocation id, BlockPos origin, int radius) {
            if (FIND == null || VALID == null || SOIL == null || GENERATE == null || LEVEL_CONTEXT == null || NEW_CONTEXT == null) {
                return Optional.empty();
            }
            try {
                Object species = FIND.invoke(id);
                if (species == null || !(boolean) VALID.invoke(species)) {
                    if (!warned) ExileCore.LOGGER.warn("exile_core:species names {}, which Dynamic Trees has no species for", id);
                    warned = true;
                    return Optional.empty();
                }
                BlockPos soil = origin;
                if (!(boolean) SOIL.invoke(species, (LevelAccessor) level, soil, level.getBlockState(soil))) {
                    soil = origin.below();
                    if (!(boolean) SOIL.invoke(species, (LevelAccessor) level, soil, level.getBlockState(soil))) return Optional.of(false);
                }
                Holder<Biome> biome = level.getBiome(soil);
                Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom());
                Object context = NEW_CONTEXT.invoke(LEVEL_CONTEXT.invoke((LevelAccessor) level), species, soil, soil.mutable(),
                        biome, facing, radius, true);
                return Optional.of((boolean) GENERATE.invoke(species, context));
            } catch (Throwable e) {
                if (!warned) ExileCore.LOGGER.error("Dynamic Trees refused to grow {} at {}", id, origin, e);
                warned = true;
                return Optional.of(false);
            }
        }
    }
}
