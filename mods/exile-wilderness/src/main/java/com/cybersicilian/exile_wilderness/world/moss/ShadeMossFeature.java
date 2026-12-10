package com.cybersicilian.exile_wilderness.world.moss;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.ShadedSide;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Moss on the shaded side (#1785): in damp, mild country, rock faces and thick trunks carry moss on the side away from
 * the sun's path ({@link ShadedSide}), so a traveller can tell direction without a compass. Rock is
 * {@code #exile_wilderness:moss_rock}; a trunk counts only where it is at least two logs across. The moss is Immersive
 * Weathering's own thin layer, so one mod owns moss and its spreading; without that mod nothing is placed.
 * Runs once a chunk, in the last step, after trees and boulders stand.
 */
public final class ShadeMossFeature extends Feature<NoneFeatureConfiguration> {
    public static final TagKey<Block> ROCK = TagKey.create(Registries.BLOCK, ExileWilderness.id("moss_rock"));
    private static final ResourceLocation MOSS = ResourceLocation.fromNamespaceAndPath("immersive_weathering", "moss");
    /** Columns tried in a chunk, how far down from the surface each looks, and the most faces one patch covers. */
    private static final int COLUMNS = 40, DEPTH = 12, PATCH = 7;
    /** The least rain and the temperatures moss grows in. */
    private static final float DAMP = 0.4f, COLDEST = 0.15f, HOTTEST = 0.95f;
    /** Where the sides hardly differ no moss is laid: it would tell a traveller nothing. */
    private static final double LEAST = 0.25;

    public ShadeMossFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    /** The shaded side in a level, or toward the map's north off the globe, where vanilla's sun favours neither. */
    public static ShadedSide side(WorldGenLevel level, double x, double z) {
        Geo.Frame frame = GeoFrames.server(level.getLevel().dimension());
        return frame == null ? new ShadedSide(new Dir(0, 0, -1), 1) : ShadedSide.at(LocalSky.CALIBRATION, frame, x, z);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!(BuiltInRegistries.BLOCK.get(MOSS) instanceof MultifaceBlock moss)) {
            return false;
        }
        WorldGenLevel level = ctx.level();
        int ox = ctx.origin().getX() & ~15, oz = ctx.origin().getZ() & ~15;
        ShadedSide side = side(level, ox + 8, oz + 8);
        if (side.weight() < LEAST) {
            return false;
        }
        RandomSource random = ctx.random();
        boolean placed = false;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < COLUMNS; i++) {
            int x = ox + random.nextInt(16), z = oz + random.nextInt(16);
            Direction face = face(side.dir(), random);
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            for (int d = 0; d < DEPTH; d++) {
                at.set(x, top - d, z);
                // Open faces only: the side must show above the ground beside it, so caves are never searched.
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + face.getStepX(), z + face.getStepZ()) > at.getY()
                        && !level.canSeeSky(at.relative(face))) {
                    break;
                }
                if (grows(level, at, face) && damp(level, at)) {
                    placed |= patch(level, at.immutable(), face, moss, random);
                    break;
                }
            }
        }
        return placed;
    }

    private static boolean damp(WorldGenLevel level, BlockPos at) {
        Biome.ClimateSettings c = level.getBiome(at).value().getModifiedClimateSettings();
        return c.hasPrecipitation() && c.downfall() >= DAMP && c.temperature() >= COLDEST && c.temperature() <= HOTTEST;
    }

    /** A block face for the shaded direction: the nearer of the two compass faces more often the squarer it is to it. */
    public static Direction face(Dir side, RandomSource random) {
        Direction ew = side.x() > 0 ? Direction.EAST : Direction.WEST, ns = side.z() > 0 ? Direction.SOUTH : Direction.NORTH;
        double x = side.x() * side.x(), z = side.z() * side.z();
        // Never the face that is off the shaded side by more than about 60 degrees.
        if (x < 0.2) return ns;
        if (z < 0.2) return ew;
        return random.nextDouble() * (x + z) < x ? ew : ns;
    }

    /** Rock or a thick trunk whose side is bare: full on that side, with air against it. */
    public static boolean grows(LevelAccessor level, BlockPos at, Direction face) {
        BlockState state = level.getBlockState(at);
        boolean log = state.is(BlockTags.LOGS);
        if (!log && !state.is(ROCK)) return false;
        if (!level.getBlockState(at.relative(face)).isAir() || !state.isFaceSturdy(level, at, face)) return false;
        return !log || level.getBlockState(at.relative(face.getOpposite())).is(BlockTags.LOGS)
                || level.getBlockState(at.relative(face.getClockWise())).is(BlockTags.LOGS)
                || level.getBlockState(at.relative(face.getCounterClockWise())).is(BlockTags.LOGS);
    }

    /** A patch of moss on one face and its neighbours in the same plane, walking up and down more than across. */
    public static boolean patch(LevelAccessor level, BlockPos from, Direction face, MultifaceBlock moss, RandomSource random) {
        int size = 2 + random.nextInt(PATCH - 1);
        BlockPos at = from;
        boolean any = false;
        for (int i = 0; i < size; i++) {
            if (grows(level, at, face)) {
                Direction onto = face.getOpposite();
                BlockState laid = moss.defaultBlockState();
                if (laid.hasProperty(MultifaceBlock.getFaceProperty(onto))) {
                    level.setBlock(at.relative(face), laid.setValue(MultifaceBlock.getFaceProperty(onto), true), Block.UPDATE_CLIENTS);
                    any = true;
                }
            }
            int turn = random.nextInt(6);
            at = turn < 2 ? at.below() : turn < 3 ? at.above() : turn < 5 ? at.relative(face.getClockWise())
                    : at.relative(face.getCounterClockWise());
            if (at.distManhattan(from) > 4) at = from;
        }
        return any;
    }
}
