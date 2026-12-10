package com.cybersicilian.exile_frontier.boss.thrummother;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * The Waxen Hollow as a world feature (#53): a comb-lined cave ({@link WaxenHollow}) whose deepest room is the Royal
 * Chamber, rare in jungles, the Verdigris Wilds and the Heathmoor (the Settling ring's site, Terraria audit F1). It is
 * built round the middle of its chunk so all of it falls in the chunks a feature may write, and not under water.
 * <p>Its galleries are furnished from {@link Config}: a mossy floor with {@code floor_flora} on it, {@code ceiling_flora}
 * hanging, a light now and then, and wild hives. Frontier places no hive block itself: each hive is a configured
 * feature named in {@code hives} (Complicated Bees' {@code complicated_bee_nest}, set to a species, in the pack's
 * datapack), looked up when the Hollow is placed, so a run without the bees still builds the Hollow, hiveless.
 */
public final class WaxenHollowFeature extends Feature<WaxenHollowFeature.Config> {
    private static final int FLORA_IN = 5, CEILING_IN = 7, LIGHT_IN = 14;

    /** Where a room's hives hang: from its ceiling, or on its walls over the floor. */
    public enum Surface implements StringRepresentable {
        CEILING("ceiling"), WALL("wall");

        public static final Codec<Surface> CODEC = StringRepresentable.fromEnum(Surface::values);
        private final String name;

        Surface(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** One kind of wild hive: a configured feature's id and its share of the hives. */
    public record Hive(ResourceLocation feature, int weight) {
        public static final Codec<Hive> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("feature").forGetter(Hive::feature),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Hive::weight)).apply(i, Hive::new));
    }

    /** The Hollow's furnishing: its wall and light blocks, its flora and its wild hives per room. */
    public record Config(BlockStateProvider wall, BlockStateProvider light, BlockStateProvider floorFlora,
            BlockStateProvider ceilingFlora, List<Hive> hives, int hivesPerRoom, Surface surface)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("wall").forGetter(Config::wall),
                BlockStateProvider.CODEC.fieldOf("light").forGetter(Config::light),
                BlockStateProvider.CODEC.fieldOf("floor_flora").forGetter(Config::floorFlora),
                BlockStateProvider.CODEC.fieldOf("ceiling_flora").forGetter(Config::ceilingFlora),
                Hive.CODEC.listOf().optionalFieldOf("hives", List.of()).forGetter(Config::hives),
                Codec.intRange(0, 16).optionalFieldOf("hives_per_room", 2).forGetter(Config::hivesPerRoom),
                Surface.CODEC.optionalFieldOf("surface", Surface.CEILING).forGetter(Config::surface)).apply(i, Config::new));
    }

    public WaxenHollowFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        int x = (ctx.origin().getX() & ~15) + 8, z = (ctx.origin().getZ() & ~15) + 8;
        int ground = Integer.MAX_VALUE;
        for (int[] s : WaxenHollow.samples()) {
            int h = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x + s[0], z + s[1]);
            if (wet(level, new BlockPos(x + s[0], h, z + s[1]))) return false;
            ground = Math.min(ground, h);
        }
        BlockPos c = new BlockPos(x, ground - WaxenHollow.SINK, z);
        if (c.getY() - 10 <= level.getMinBuildHeight()) return false;
        int mouthTop = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x + WaxenHollow.MOUTH_X, z + WaxenHollow.MOUTH_Z);
        WaxenHollow.build(level, c, mouthTop, ctx.config().wall().getState(random, c));
        furnish(ctx, c);
        return true;
    }

    private static boolean wet(WorldGenLevel level, BlockPos top) {
        return !level.getFluidState(top).isEmpty() || !level.getFluidState(top.below()).isEmpty();
    }

    /** Floors, flora, lights and hives in every gallery room. */
    private static void furnish(FeaturePlaceContext<Config> ctx, BlockPos c) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        Config config = ctx.config();
        BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
        for (WaxenHollow.Room room : WaxenHollow.ROOMS) {
            BlockPos centre = room.centre(c);
            List<BlockPos> ceiling = new ArrayList<>(), walls = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-room.r(), 0, -room.r()),
                    centre.offset(room.r(), 2 * WaxenHollow.ROOM_RY, room.r()))) {
                if (!WaxenHollow.inRoom(centre, room.r(), p) || !level.getBlockState(p).isAir()) continue;
                BlockPos below = p.below(), above = p.above();
                if (p.getY() == centre.getY() && solid(level, below)) {
                    level.setBlock(below, moss, Block.UPDATE_CLIENTS);
                    if (random.nextInt(FLORA_IN) == 0) set(level, p, config.floorFlora().getState(random, p));
                    continue;
                }
                if (solid(level, above)) {
                    if (random.nextInt(LIGHT_IN) == 0) set(level, above, config.light().getState(random, above));
                    else if (random.nextInt(CEILING_IN) == 0) set(level, p, config.ceilingFlora().getState(random, p));
                    else ceiling.add(p.immutable());
                } else if (p.getY() > centre.getY() + 1 && besideWall(level, p)) {
                    walls.add(p.immutable());
                }
            }
            hives(ctx, config.surface() == Surface.CEILING || walls.isEmpty() ? ceiling : walls);
        }
    }

    /** Hangs {@code hivesPerRoom} hives on as many of {@code spots}, each drawn by weight from the config's hives. */
    private static void hives(FeaturePlaceContext<Config> ctx, List<BlockPos> spots) {
        Config config = ctx.config();
        int total = config.hives().stream().mapToInt(Hive::weight).sum();
        if (total <= 0 || spots.isEmpty()) return;
        var registry = ctx.level().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        RandomSource random = ctx.random();
        for (int n = 0; n < config.hivesPerRoom() && !spots.isEmpty(); n++) {
            BlockPos at = spots.remove(random.nextInt(spots.size()));
            int roll = random.nextInt(total);
            for (Hive hive : config.hives()) {
                roll -= hive.weight();
                if (roll >= 0) continue;
                ConfiguredFeature<?, ?> feature = registry.get(hive.feature());
                if (feature != null) feature.place(ctx.level(), ctx.chunkGenerator(), random, at);
                break;
            }
        }
    }

    private static boolean solid(WorldGenLevel level, BlockPos p) {
        return level.getBlockState(p).isFaceSturdy(level, p, Direction.UP) || level.getBlockState(p).isFaceSturdy(level, p, Direction.DOWN);
    }

    private static boolean besideWall(WorldGenLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (solid(level, p.relative(d))) return true;
        return false;
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, Block.UPDATE_CLIENTS);
    }
}
