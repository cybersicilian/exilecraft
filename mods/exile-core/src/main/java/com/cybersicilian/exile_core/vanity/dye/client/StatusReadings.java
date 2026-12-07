package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.vanity.dye.DyeBlend;
import com.cybersicilian.exile_core.vanity.dye.DyeKind;
import com.cybersicilian.exile_core.vanity.dye.WarmthSync;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * A status dye's colour, worked out on the client for each wearer each frame: the reading (0 to 1) mapped across the
 * kind's three colours, so everyone who sees the wearer reads it (docs/dyes.md: Terraria's hair dyes made diegetic).
 */
final class StatusReadings {
    private StatusReadings() {}

    /** Running pace that reads as the top colour, blocks a tick (a sprint is about 0.28). */
    private static final float FAST = 0.4f;

    static int colour(DyeKind kind, LivingEntity wearer) {
        float x = kind.reads().map(r -> switch (r) {
            case HEALTH -> 1f - wearer.getHealth() / Math.max(1f, wearer.getMaxHealth());
            case DEPTH -> depth(wearer);
            case HOUR -> hour(wearer.level().getDayTime());
            case WARMTH -> warmth(wearer);
            case SPEED -> (float) Math.hypot(wearer.getX() - wearer.xo, wearer.getZ() - wearer.zo) / FAST;
        }).orElse(0f);
        return DyeBlend.ramp(kind.colours(), x);
    }

    /** 0 at build height, 0.2 at sea level (the surface reads pale), 1 at the world floor. */
    private static float depth(LivingEntity e) {
        Level l = e.level();
        double y = e.getY(), sea = l.getSeaLevel();
        if (y >= sea) return 0.2f * (1f - (float) ((y - sea) / Math.max(1, l.getMaxBuildHeight() - sea)));
        return 0.2f + 0.8f * (float) ((sea - y) / Math.max(1, sea - l.getMinBuildHeight()));
    }

    /** Dawn 0, through the day to dusk 0.5, night 1 soon after, and back to dawn before sunrise. */
    private static float hour(long dayTime) {
        float f = Math.floorMod(dayTime, 24000L) / 24000f;   // 0 is sunrise
        if (f < 0.5f) return f;
        if (f < 0.58f) return 0.5f + (f - 0.5f) / 0.08f * 0.5f;
        if (f < 0.95f) return 1f;
        return 1f - (f - 0.95f) / 0.05f;
    }

    /**
     * The warmth at the wearer: the server's climate reading when it has sent one (rooms, heat sources, the local sun;
     * {@link WarmthSync}, #1566), else the outdoor biome and altitude reading. -5 °C cold, 15 mild, 35 hot.
     */
    private static float warmth(LivingEntity e) {
        double c = WarmthSync.heard(e.getId()).map(Integer::doubleValue)
                .orElseGet(() -> RoomClimates.VANILLA.celsius(e.level(), e.blockPosition()));
        return Mth.clamp((float) (c + 5.0) / 40f, 0f, 1f);
    }
}
