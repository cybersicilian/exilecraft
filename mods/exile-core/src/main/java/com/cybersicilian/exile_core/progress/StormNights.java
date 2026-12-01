package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.server.level.ServerPlayer;

/**
 * A storm night ({@value #ID}): it begins when thunder rolls over a player after dark (the local storm over their
 * head under Core's weather, else the world's) and ends at dawn, whether or not the storm has passed. Living through
 * it fires {@link Ordeals#TRIGGER}.
 */
final class StormNights {
    static final String ID = "exile_core:storm_night";

    private StormNights() {}

    static void init() {
        Ordeals.add(ID, (player, witness) -> {
            if (!player.level().dimensionType().hasSkyLight() || !player.level().isNight()) return false;
            return witness || Sky.thunderingNear(player.level(), player.blockPosition());
        });
    }
}
