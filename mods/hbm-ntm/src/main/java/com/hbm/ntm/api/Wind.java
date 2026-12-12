package com.hbm.ntm.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Which way the wind blows (#3401, the downwind fallout plume of docs/plans/hbm-port.md § 2.2). The pack installs its
 * weather's wind (Exile Core's {@code Sky.wind}); until it does the air is still and a crater has no plume.
 */
public interface Wind {
    /** The wind's push at {@code pos}; its horizontal part points downwind. Zero when still. */
    Vec3 at(ServerLevel level, BlockPos pos);

    Wind STILL = (level, pos) -> Vec3.ZERO;

    static Wind get() { return Holder.wind; }

    static void install(Wind wind) { Holder.wind = wind == null ? STILL : wind; }

    /** The installed wind's slot (interfaces hold no mutable fields). */
    final class Holder {
        private static volatile Wind wind = STILL;

        private Holder() {}
    }
}
