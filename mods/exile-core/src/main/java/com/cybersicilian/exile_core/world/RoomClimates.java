package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

/**
 * A real room's climate (#436): the scanner's tally of what warms, chills, dampens and shelters a room, and the
 * outdoor climate where it stands. The model itself is {@link RoomClimate}, pure and tested. Outdoors reads the
 * vanilla biome (altitude included); when Core's climate (#21) lands, only {@link #outdoor} changes.
 */
public final class RoomClimates {
    /** Lit blocks that warm a room: the alchemy heat sources, furnaces, blaze burners. */
    public static final TagKey<Block> HEAT = tag("room_heat");
    /** Blocks that chill a room: ice and snow. */
    public static final TagKey<Block> COLD = tag("room_cold");
    /** Shell blocks that insulate well (wool, earth, terracotta); glass insulates not at all, the rest halfway. */
    public static final TagKey<Block> INSULATING = tag("room_insulating");

    private RoomClimates() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** The climate of the room around {@code pos} (or outdoors when it is not in a closed room). */
    public static RoomClimate.Reading at(Level level, BlockPos pos, double sun) {
        return RoomClimate.read(effectsAt(level, pos), outdoor(level, pos), sun);
    }

    /** The climate effects of the room around {@code pos}: the cell itself, or the first open cell beside it. */
    public static RoomClimate.Effects effectsAt(Level level, BlockPos pos) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        BlockPos start = openCellAt(grid, pos);
        if (start == null) return RoomClimate.Effects.NONE;
        RoomScan.Room room = RoomScan.scan(grid, new Pos(start.getX(), start.getY(), start.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        return RoomSummaries.of(level, room).climate();
    }

    private static BlockPos openCellAt(LevelBlockGrid grid, BlockPos pos) {
        if (grid.kind(pos.getX(), pos.getY(), pos.getZ()) == BlockGrid.Kind.OPEN) return pos;
        Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};
        for (Direction d : order) {
            BlockPos n = pos.relative(d);
            if (grid.kind(n.getX(), n.getY(), n.getZ()) == BlockGrid.Kind.OPEN) return n;
        }
        return null;
    }

    /** The climate outside at {@code pos}: the biome's temperature (cooled by altitude) and rainfall, wetter in rain. */
    public static RoomClimate.Outdoor outdoor(Level level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        Biome.ClimateSettings climate = biome.getModifiedClimateSettings();
        double humidity = climate.downfall();
        if (Sky.precipitating(level, pos)) humidity += 0.2;
        return new RoomClimate.Outdoor(RoomClimate.celsiusAt(climate.temperature(), pos.getY()), Math.min(1.0, humidity));
    }

    /** Sun on a glass roof now: 1 by day, 0 by night. */
    public static double sunNow(Level level) { return level.isDay() ? 1.0 : 0.0; }

    /** Counts one room's climate effects while {@link RoomSummaries} walks its interior and shell. */
    static final class Tally {
        private final Level level;
        private int heat, cold, water, skyGlass, shellBlocks, topY = Integer.MIN_VALUE;
        private long sumX, sumZ, cells;
        private double insulation;

        Tally(Level level) { this.level = level; }

        void interior(BlockPos at, BlockState s) {
            block(at, s);
            topY = Math.max(topY, at.getY());
            sumX += at.getX();
            sumZ += at.getZ();
            cells++;
        }

        void shell(BlockPos at, BlockState s) {
            if (s.isAir()) return;
            block(at, s);
            shellBlocks++;
            boolean glass = s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES);
            insulation += glass ? 0.0 : s.is(INSULATING) ? 1.0 : 0.5;
            if (glass && level.canSeeSky(at.above())) skyGlass++;
        }

        private void block(BlockPos at, BlockState s) {
            if (s.is(HEAT) && (!s.hasProperty(BlockStateProperties.LIT) || s.getValue(BlockStateProperties.LIT))) heat++;
            if (s.is(COLD)) cold++;
            if (s.is(Blocks.WATER_CAULDRON) || (level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at).isSource())) {
                water++;
            }
        }

        RoomClimate.Effects effects(RoomScan.Room room, int crops) {
            if (cells == 0) return RoomClimate.Effects.NONE;
            int cx = (int) Math.floorDiv(sumX, cells), cz = (int) Math.floorDiv(sumZ, cells);
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
            // Blocks above the ceiling: the roof itself doesn't count, earth piled on it does.
            int cover = Math.max(0, surface - topY - 2);
            double ins = shellBlocks == 0 ? 0.0 : insulation / shellBlocks;
            return new RoomClimate.Effects(room.enclosed(), room.volume(), room.floorArea(), heat, cold, water, crops,
                    skyGlass, cover, ins);
        }
    }
}
