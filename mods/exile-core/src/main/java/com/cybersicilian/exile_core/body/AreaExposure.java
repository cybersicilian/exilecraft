package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Area;
import com.cybersicilian.exile.rules.body.Pressure;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The {@code area} exposure trigger (#1169): a dose each second while a player stands in a place. A source names a
 * biome tag and a dimension (either may be left out) and the rest of the place as {@link Area} reads it:
 * <pre>{ "trigger": "area", "biomes": "#exile_core:exposure/ash_air", "dimension": "minecraft:the_nether",
 *   "min_y": -64, "max_y": 0, "min_light": 0, "max_light": 15, "min_pollution": 0.5, "storm": true, "shelter": 6 }</pre>
 * Light is the head's, sky darkening counted; pollution is the chunk's pressure ({@code PollutionAccess}, 0 to 1);
 * {@code storm} wants the open sky with a thunderstorm overhead ({@link Sky#thunderingAt}); {@code shelter} is how
 * far above the head a solid block still counts as a roof (in the Nether, where no sky is ever open, it is the only
 * roof there is); {@code "room": true} asks more: only standing in an enclosed room ({@link RoomClimates#inRoom}, Core's
 * room scanner) keeps it off, so an overhang or a cave mouth doesn't (Ian, 30 Nov 2026, for ash air).
 *
 * <p>The Deep (#1170) adds a depth band: {@code "min_depth": 24, "band": 10, "underwater": true} doses from 24 blocks
 * below sea level, once more for every ten further down, and only with water over the head, so a sealed room or a
 * diving bell holds air; {@code "breath": 2} also squeezes that many air ticks a band each second (Respiration's
 * oxygen bonus cuts it, water breathing makes it moot); {@code "sealed_vehicles"} names an entity-type tag whose riders
 * it exempts subject to any configured hull rating and damage state.
 *
 * <p>Land contamination (#2524): {@code "min_contamination": 1} doses where the chunk's contamination
 * ({@link LandContamination}) plus what the player carries in scraped soil reaches 1, once more for every further 1
 * ({@link Contamination#bands}). With {@code "room": true} a sealed room keeps the land's share off, not the soil in
 * your pockets.
 */
public final class AreaExposure {
    /**
     * Where an {@code area} source doses: the biome and dimension, then the rest of the place; {@code room}: only an
     * enclosed room shelters; {@code breath}: air ticks squeezed a band each second; {@code sealedVehicles}: riders of
     * these are out of reach (null for none); {@code minContamination}: the land contamination of one band (0: not asked).
     */
    public record Where(TagKey<Biome> biomes, ResourceKey<Level> dimension, Area area, boolean room, int breath,
                        TagKey<EntityType<?>> sealedVehicles, double minContamination, boolean pressureCurve, int hullRating) {
        public Where(TagKey<Biome> biomes, ResourceKey<Level> dimension, Area area, boolean room, int breath,
                     TagKey<EntityType<?>> sealedVehicles, double minContamination) {
            this(biomes, dimension, area, room, breath, sealedVehicles, minContamination, false, 0);
        }
        /** A place that asks nothing of land contamination. */
        public Where(TagKey<Biome> biomes, ResourceKey<Level> dimension, Area area, boolean room, int breath,
                     TagKey<EntityType<?>> sealedVehicles) {
            this(biomes, dimension, area, room, breath, sealedVehicles, 0);
        }
    }

    private AreaExposure() {}

    static Where parse(JsonObject o) {
        TagKey<Biome> biomes = o.has("biomes")
                ? TagKey.create(Registries.BIOME, ExposureTable.tagId(GsonHelper.getAsString(o, "biomes"))) : null;
        ResourceKey<Level> dim = o.has("dimension")
                ? ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(GsonHelper.getAsString(o, "dimension"))) : null;
        Area a = Area.ANYWHERE;
        Area area = new Area(GsonHelper.getAsInt(o, "min_y", a.minY()), GsonHelper.getAsInt(o, "max_y", a.maxY()),
                GsonHelper.getAsInt(o, "min_light", a.minLight()), GsonHelper.getAsInt(o, "max_light", a.maxLight()),
                GsonHelper.getAsDouble(o, "min_pollution", a.minPollution()), GsonHelper.getAsBoolean(o, "storm", false),
                GsonHelper.getAsInt(o, "shelter", 0), GsonHelper.getAsInt(o, "min_depth", a.minDepth()),
                GsonHelper.getAsInt(o, "band", 0), GsonHelper.getAsBoolean(o, "underwater", false));
        TagKey<EntityType<?>> sealed = o.has("sealed_vehicles") ? TagKey.create(Registries.ENTITY_TYPE,
                ExposureTable.tagId(GsonHelper.getAsString(o, "sealed_vehicles"))) : null;
        return new Where(biomes, dim, area, GsonHelper.getAsBoolean(o, "room", false),
                GsonHelper.getAsInt(o, "breath", 0), sealed, GsonHelper.getAsDouble(o, "min_contamination", 0),
                GsonHelper.getAsBoolean(o, "pressure_curve", false), GsonHelper.getAsInt(o, "hull_rating", 0));
    }

    /** Whether {@code player} stands where {@code s} doses now (before any worn protection). */
    public static boolean in(ServerPlayer player, ExposureTable.Source s) {
        return bands(player, s) > 0;
    }

    /** How many times over {@code s} doses {@code player} now ({@link Area#bands}; 0 when it doesn't). */
    public static int bands(ServerPlayer player, ExposureTable.Source s) {
        return bandsAt(player,s,player.blockPosition(),BlockPos.containing(player.getEyePosition()),false);
    }

    /** Ambient sample: a vehicle at the observer's position does not protect an exposed spot ahead. */
    static int bandsAt(ServerPlayer player, ExposureTable.Source s, BlockPos feet, BlockPos head, boolean sample) {
        Where w = s.where();
        if (w == null) return 0;
        ServerLevel level = player.serverLevel();
        if (w.dimension() != null && !level.dimension().equals(w.dimension())) return 0;
        if (w.biomes() != null && !level.getBiome(feet).is(w.biomes())) return 0;
        Entity vehicle = sample ? null : player.getVehicle();
        int depth = level.getSeaLevel() - feet.getY();
        if (w.sealedVehicles() != null && vehicle != null && vehicle.getType().is(w.sealedVehicles())
                && (!w.pressureCurve() || Pressure.sealed(depth, w.hullRating(), FathomHull.leaking(vehicle)))) return 0;
        Area.Here here = here(player, level, feet, head, w.area(), sample);
        int n = w.area().bands(here);
        if (n > 0 && w.pressureCurve()) n = Pressure.bands(depth);
        if (n == 0) return 0;
        if (w.minContamination() > 0) return n * contaminated(player, level, feet, w);
        return !w.room() || RoomClimates.inRoom(level, feet) == null ? n : 0;  // the room scan last: it is the dear test
    }

    /** 1 warns an occupant approaching its rating; 2 means it is exceeded. */
    static int hullWarning(ServerPlayer player, Where w) {
        if (w == null || !w.pressureCurve() || w.hullRating() <= 0 || w.sealedVehicles() == null
                || w.dimension() != null && !player.serverLevel().dimension().equals(w.dimension())) return 0;
        Entity vehicle = player.getVehicle();
        if (vehicle == null || !vehicle.getType().is(w.sealedVehicles())) return 0;
        int depth = player.serverLevel().getSeaLevel() - player.blockPosition().getY();
        if (depth > w.hullRating()) return 2;
        return depth >= w.hullRating() - 100 ? 1 : 0;
    }

    /** Land-contamination bands at {@code feet}: the chunk's level (unless a sealed room keeps it off) plus soil carried. */
    private static int contaminated(ServerPlayer player, ServerLevel level, BlockPos feet, Where w) {
        double land = LandContamination.at(level, feet);
        double carried = LandContamination.carried(player);
        if (land + carried < w.minContamination()) return 0;  // clean ground: no room scan
        if (land > 0 && w.room() && RoomClimates.inRoom(level, feet) != null) land = 0;
        return Contamination.bands(land + carried, w.minContamination());
    }

    /**
     * The dose a second every land-contamination source gives {@code player} now, before worn shielding: what a Geiger
     * counter hears of the ground (#2524).
     */
    public static double contaminationDose(ServerPlayer player) {
        double dose = 0;
        for (ExposureTable.Source s : ExposureTable.INSTANCE.sources(ExposureTable.Trigger.AREA)) {
            if (s.where() != null && s.where().minContamination() > 0) dose += s.amount() * bands(player, s);
        }
        return dose;
    }

    /**
     * The Deep's band where {@code player} stands, by depth alone ({@link Area#bandAt}): the highest band of any
     * depth-banded {@code area} source whose biome and dimension match, whether or not it reaches them there (a diving
     * bell, a submarine, the surface above). What a sounding reads (#1299: Tide's depth meter); 0 outside the Deep.
     */
    public static int depthBand(ServerPlayer player, List<ExposureTable.Source> sources) {
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        int depth = level.getSeaLevel() - feet.getY(), band = 0;
        for (ExposureTable.Source s : sources) {
            Where w = s.where();
            if (w == null) continue;
            int candidate = w.pressureCurve() ? Pressure.bands(depth) : w.area().bandAt(depth);
            if (candidate <= band) continue;
            if (w.dimension() != null && !level.dimension().equals(w.dimension())) continue;
            if (w.biomes() != null && !level.getBiome(feet).is(w.biomes())) continue;
            band = candidate;
        }
        return band;
    }

    /** {@link #depthBand(ServerPlayer, List)} over the loaded {@code area} sources. */
    public static int depthBand(ServerPlayer player) {
        return depthBand(player, ExposureTable.INSTANCE.sources(ExposureTable.Trigger.AREA));
    }

    /** Squeezes {@code bands} bands of {@code s}'s breath out of {@code player} (never below an empty bar: drowning stays vanilla's). */
    public static void breathe(ServerPlayer player, ExposureTable.Source s, int bands) {
        if (s.where() == null || player.canBreatheUnderwater() || MobEffectUtil.hasWaterBreathing(player)) return;
        int drain = Area.breathDrain(s.where().breath(), bands, player.getAttributeValue(Attributes.OXYGEN_BONUS));
        if (drain > 0) player.setAirSupply(Math.max(0, player.getAirSupply() - drain));
    }

    /** What {@code area} asks of the spot; what it doesn't ask is left at a value it never looks at. */
    private static Area.Here here(ServerPlayer player, ServerLevel level, BlockPos feet, BlockPos head, Area area, boolean sample) {
        boolean lit = area.minLight() > 0 || area.maxLight() < 15;
        int light = lit ? level.getMaxLocalRawBrightness(head) : 0;
        double air = area.minPollution() > 0 ? ExileServices.pollution().pressure(level, feet, 0) : 0;
        // open as rain falls (vanilla's isRainingAt): nothing that blocks motion overhead, so any roof, glass included,
        // keeps a storm off; sky light would pass glass and lags the block change by a tick
        boolean open = area.storm() && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, head).getY() <= head.getY();
        boolean storming = open && Sky.thunderingAt(level, feet);
        // A Sable cabin displaces water at the eyes without changing the surrounding world's blocks.
        // Use the same eye sample as drowning. Water breathing still affects only the breath drain.
        boolean wet = area.underwater() && (sample ? level.getFluidState(head).is(FluidTags.WATER) : player.isEyeInFluid(FluidTags.WATER));
        return new Area.Here(feet.getY(), light, air, open, storming, roof(level, head, area.shelter()),
                level.getSeaLevel() - feet.getY(), wet);
    }

    /** Blocks from {@code head} up to the first solid block within {@code reach}, or {@link Area#NO_ROOF}. */
    static int roof(Level level, BlockPos head, int reach) {
        BlockPos.MutableBlockPos p = head.mutable();
        for (int up = 1; up <= reach; up++) {
            if (level.getBlockState(p.move(0, 1, 0)).blocksMotion()) return up;
        }
        return Area.NO_ROOF;
    }
}
