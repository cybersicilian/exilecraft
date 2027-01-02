package com.cybersicilian.exile_core.sky;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.world.Geo;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Same local sky, year and chunk-centre convention as the world's daylight test.
 * Angles are in degrees after inverse pattern rotation. South is zero, east +90. */
public final class SkySight {
    private SkySight() {}

    public static Sky.View at(ServerLevel level, BlockPos eye) {
        var frame = LocalSky.frame(level);
        if (frame == null) return Sky.vanillaView(level.getDayTime());
        var place = Geo.at(frame, (eye.getX() & ~15) + 8, 0, (eye.getZ() & ~15) + 8);
        return Sky.view(LocalSky.moment(level, level.getDayTime()), place.latitude(), place.longitude());
    }

    public static void target(CompoundTag values, String body, Dir ray, int rotation) {
        double x = ray.x(), z = ray.z();
        for (int i = 0; i < Math.floorMod(rotation, 4); i++) {
            double old = x;
            x = z;
            z = -old;
        }
        values.putString("target", body);
        values.putFloat("azimuth", (float) Math.toDegrees(Math.atan2(x, z)));
        values.putFloat("elevation", (float) Math.toDegrees(Math.atan2(ray.y(), Math.hypot(x, z))));
    }
}
