package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Area;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * The {@code area} exposure trigger (#1169): a dose each second while a player stands in a place. A source names a
 * biome tag and a dimension (either may be left out) and the rest of the place as {@link Area} reads it:
 * <pre>{ "trigger": "area", "biomes": "#exile_core:exposure/ash_air", "dimension": "minecraft:the_nether",
 *   "min_y": -64, "max_y": 0, "min_light": 0, "max_light": 15, "min_pollution": 0.5, "storm": true, "shelter": 6 }</pre>
 * Light is the head's, sky darkening counted; pollution is the chunk's pressure ({@code PollutionAccess}, 0 to 1);
 * {@code storm} wants the open sky with a thunderstorm overhead ({@link Sky#thunderingAt}); {@code shelter} is how
 * far above the head a solid block still counts as a roof (in the Nether, where no sky is ever open, it is the only
 * roof there is).
 */
public final class AreaExposure {
    /** Where an {@code area} source doses: the biome and dimension, then the rest of the place. */
    public record Where(TagKey<Biome> biomes, ResourceKey<Level> dimension, Area area) {}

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
                GsonHelper.getAsInt(o, "shelter", 0));
        return new Where(biomes, dim, area);
    }

    /** Whether {@code player} stands where {@code s} doses now (before any worn protection). */
    public static boolean in(ServerPlayer player, ExposureTable.Source s) {
        Where w = s.where();
        if (w == null) return false;
        ServerLevel level = player.serverLevel();
        if (w.dimension() != null && !level.dimension().equals(w.dimension())) return false;
        BlockPos feet = player.blockPosition();
        if (w.biomes() != null && !level.getBiome(feet).is(w.biomes())) return false;
        return w.area().doses(here(level, feet, BlockPos.containing(player.getEyePosition()), w.area()));
    }

    /** What {@code area} asks of the spot; what it doesn't ask is left at a value it never looks at. */
    static Area.Here here(ServerLevel level, BlockPos feet, BlockPos head, Area area) {
        boolean lit = area.minLight() > 0 || area.maxLight() < 15;
        int light = lit ? level.getMaxLocalRawBrightness(head) : 0;
        double air = area.minPollution() > 0 ? ExileServices.pollution().pressure(level, feet, 0) : 0;
        boolean open = area.storm() && level.canSeeSky(head);
        boolean storming = open && Sky.thunderingAt(level, feet);
        return new Area.Here(feet.getY(), light, air, open, storming, roof(level, head, area.shelter()));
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
