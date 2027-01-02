package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile_core.house.ChunkStamps;
import com.cybersicilian.exile.rules.Pos;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A real room's climate (#436): the scanner's tally of what warms, chills, dampens and shelters a room, and the
 * outdoor climate where it stands. The model itself is {@link RoomClimate}, pure and tested. Outdoors reads the
 * vanilla biome, the season ({@link #installOutdoor}), altitude, the local air's pollution and warm springs nearby;
 * when Core's climate (#21) lands, only {@link #outdoor} changes.
 */
public final class RoomClimates {
    /** Lit blocks that warm a room: the alchemy heat sources, furnaces, blaze burners. */
    public static final TagKey<Block> HEAT = tag("room_heat");
    /** Blocks that chill a room: ice and snow. */
    public static final TagKey<Block> COLD = tag("room_cold");
    /** Shell blocks that insulate well (wool, earth, terracotta); glass insulates not at all, the rest halfway. */
    public static final TagKey<Block> INSULATING = tag("room_insulating");
    /** Bright lamps that burn nothing, counted when lit for the grow room's LIT test ({@link GrowRooms}). */
    public static final TagKey<Block> GROW_LIGHTS = tag("grow_lights");

    private RoomClimates() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** The climate of the room around {@code pos} (or outdoors when it is not in a closed room). */
    public static RoomClimate.Reading at(Level level, BlockPos pos, double sun) {
        return RoomClimate.read(effectsAt(level, pos), outdoor(level, pos), sun);
    }

    /** Ticks a station's room scan is reused ({@link #nearby}): rooms change slowly, stations ask every second. */
    public static final long REFRESH_TICKS = 1200L;

    /** Wall chemistry can change without a block edit during datapack reload. */
    public static synchronized void materialsChanged() { SCANNED.clear(); }
    private static final int CACHE_SPOTS = 512;
    private record Spot(ResourceKey<Level> dim, long pos) {}
    private record Scanned(RoomClimate.Effects effects, long at, long stamp, long[] chunks,
                           java.lang.ref.WeakReference<ServerLevel> world) {}
    private static final Map<Spot, Scanned> SCANNED = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Spot, Scanned> eldest) { return size() > CACHE_SPOTS; }
    };

    /**
     * The climate around a station at {@code pos} now: outdoors when {@code open} (under open sky), else its room,
     * refreshed on edits to connected rooms or after {@link #REFRESH_TICKS}. For blocks that ask often (racks, pans); server only.
     */
    public static RoomClimate.Reading nearby(Level level, BlockPos pos, boolean open) {
        return nearby(level, pos, open, sunNow(level, pos));
    }

    /** As {@link #nearby(Level, BlockPos, boolean)}, with the sun given ({@link RoomClimate#AVERAGE_SUN} for a day's average). */
    public static RoomClimate.Reading nearby(Level level, BlockPos pos, boolean open, double sun) {
        RoomClimate.Effects fx = open ? RoomClimate.Effects.NONE : cachedEffects(level, pos);
        return RoomClimate.read(fx, outdoor(level, pos), sun);
    }

    /**
     * The climate of the closed room around {@code pos} now (scanned as {@link #nearby} does), or null when it stands in
     * no closed room, so a caller keeps its own outdoor reading. Server only.
     */
    public static RoomClimate.Reading inRoom(Level level, BlockPos pos) {
        RoomClimate.Effects fx = cachedEffects(level, pos);
        return fx.enclosed() ? RoomClimate.read(fx, outdoor(level, pos), sunNow(level, pos)) : null;
    }

    /** Respond to pan adjustments without waiting a minute or rescanning on every station tick. */
    public static synchronized void panChanged(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        SCANNED.keySet().removeIf(s -> s.dim().equals(level.dimension())
                && pos.closerThan(BlockPos.of(s.pos()), 32));
    }

    private static synchronized RoomClimate.Effects cachedEffects(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return effectsAt(level, pos);
        Spot spot = new Spot(level.dimension(), pos.asLong());
        long now = level.getGameTime();
        Scanned s = SCANNED.get(spot);
        if (s == null || s.world().get() != server || now - s.at() >= REFRESH_TICKS || now < s.at()
                || !ChunkStamps.unchanged(server, s.chunks(), s.stamp())) {
            long stamp = ChunkStamps.version(server);
            var footprint = new java.util.HashSet<Pos>();
            footprint.add(new Pos(pos.getX(), pos.getY(), pos.getZ()));
            var room = RoomSummaries.roomAround(level, pos, RoomScan.DEFAULT_MAX_VOLUME);
            var fx = room == null || !room.enclosed() ? RoomClimate.Effects.NONE
                    : RoomAirflow.connect(level, room, RoomSummaries.localClimate(level, room), footprint);
            s = new Scanned(fx, now, stamp, ChunkStamps.chunksOf(footprint), new java.lang.ref.WeakReference<>(server));
            SCANNED.put(spot, s);
        }
        return s.effects();
    }

    /** The climate effects of the room around {@code pos}: the cell itself, or the first open cell beside it. */
    public static RoomClimate.Effects effectsAt(Level level, BlockPos pos) {
        RoomSummary room = RoomSummaries.around(level, pos);
        return room == null ? RoomClimate.Effects.NONE : room.climate();
    }

    /** The outdoor temperature at a spot, °C. A seasons mod replaces the vanilla reading ({@link #installOutdoor}). */
    @FunctionalInterface
    public interface Thermometer { double celsius(Level level, BlockPos pos); }

    /** Vanilla: the biome's temperature, cooled by altitude. */
    public static final Thermometer VANILLA = (level, pos) -> RoomClimate.celsiusAt(
            level.getBiome(pos).value().getModifiedClimateSettings().temperature(), pos.getY());

    private static volatile Thermometer thermometer = VANILLA;

    /** Called by the seasons compat (Serene Seasons) when its mod is loaded. */
    public static void installOutdoor(Thermometer t) { thermometer = t; }

    /** Chunks round a spot whose air is averaged for its pollution warming: the spot's chunk and the eight beside it. */
    public static final int SMOG_CHUNKS = 1;

    /**
     * The climate outside at {@code pos}: the biome's temperature (with the season, when a seasons mod is loaded, and
     * cooled by altitude, warmed by the local air's pollution, {@link RoomClimate#polluted} (#3007), and beside a warm
     * spring, {@link WarmSprings}) and its rainfall, wetter in rain.
     */
    public static RoomClimate.Outdoor outdoor(Level level, BlockPos pos) {
        double humidity = level.getBiome(pos).value().getModifiedClimateSettings().downfall();
        if (Sky.precipitating(level, pos)) humidity += 0.2;
        if (humidity < .3 && level instanceof ServerLevel server && server.getServer().isSameThread()
                && com.cybersicilian.exile_core.skills.FieldMarks.oasis(server, pos)) humidity = .45;
        double smog = ExileServices.pollution().pressure(level, pos, SMOG_CHUNKS);
        if (com.cybersicilian.exile_core.infinity.InfinityField.contains(level, pos, "winterheart"))
            return new RoomClimate.Outdoor(-12, Math.min(1.0, humidity));
        double celsius = RoomClimate.polluted(thermometer.celsius(level, pos), smog);
        return new RoomClimate.Outdoor(WarmSprings.warm(level, pos, celsius), Math.min(1.0, humidity));
    }

    /** Sun on a glass roof at {@code pos} now: 1 by day, 0 by night, by the sun over it (#1689). */
    public static double sunNow(Level level, BlockPos pos) { return LocalSky.dayAt(level, pos) ? 1.0 : 0.0; }

    /** Counts one room's climate effects while {@link RoomSummaries} walks its interior and shell. */
    static final class Tally {
        private final Level level;
        private int heat, cold, water, skyGlass, lamps, shellBlocks, topY = Integer.MIN_VALUE;
        private long sumX, sumZ, cells;
        private double insulation, mass, sorption;
        private RoomClimate.Control control = RoomClimate.Control.NONE;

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
            s = com.cybersicilian.exile_core.matter.MaterialBlocks.exposed(level, at, s);
            boolean glass = s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES);
            var material = com.cybersicilian.exile_core.matter.MaterialBlocks.surface(level,at,s);
            if (material.isPresent()) {
                var wall = com.cybersicilian.exile_core.matter.MaterialBlocks.shell(s,material.get());
                insulation += wall.insulation();
                mass += wall.mass();
                sorption += wall.availablePores();
            } else {
                double nativeValue = glass ? 0.0 : s.is(INSULATING) ? 1.0 : 0.5;
                if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
                    var shell = com.cybersicilian.exile_core.chemistry.MakeupData.assembly(
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()));
                    insulation += shell.insulation() + (1-shell.coverage()) * nativeValue;
                    mass += shell.mass();
                    sorption += shell.pores();
                } else insulation += nativeValue;
            }
            if (glass && level.canSeeSky(at.above())) skyGlass++;
        }

        static boolean heats(BlockState s) {
            return s.is(HEAT) && (!s.hasProperty(BlockStateProperties.LIT) || s.getValue(BlockStateProperties.LIT));
        }

        private void block(BlockPos at, BlockState s) {
            if (s.getBlock() instanceof SaltPanBlock) {
                BlockState below = level.getBlockState(at.below());
                control = control.plus(RoomClimate.Control.pan(s.getValue(SaltPanBlock.WATER),
                        s.getValue(SaltPanBlock.SALT), heats(below), below.is(COLD)));
            }
            if (heats(s)) heat++;
            if (s.is(COLD)) cold++;
            if (s.is(GROW_LIGHTS) && GrowRooms.lit(s)) lamps++;
            if (s.is(Blocks.WATER_CAULDRON) || (level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at).isSource())) {
                water++;
            }
        }

        RoomClimate.Effects effects(RoomScan.Room room, int crops) {
            if (cells == 0) return RoomClimate.Effects.NONE;
            int cx = (int) Math.floorDiv(sumX, cells), cz = (int) Math.floorDiv(sumZ, cells);
            int surface = LoadedBlockGrid.ready(level, cx, cz)
                    ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) : topY + 2;
            // Blocks above the ceiling: the roof itself doesn't count, earth piled on it does.
            int cover = Math.max(0, surface - topY - 2);
            double ins = shellBlocks == 0 ? 0.0 : insulation / shellBlocks;
            if (mass == 0 && sorption == 0)
                return new RoomClimate.Effects(room.enclosed(), room.volume(), room.floorArea(), heat, cold, water, crops,
                        skyGlass, cover, ins, lamps, control);
            return new RoomClimate.Effects(room.enclosed(), room.volume(), room.floorArea(), heat, cold, water, crops,
                    skyGlass, cover, ins, lamps, control, com.cybersicilian.exile.rules.Ventilation.Mix.STILL,
                    mass / Math.max(1, shellBlocks), sorption / Math.max(1, shellBlocks));
        }
    }
}
