package com.cybersicilian.exile_core.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where hunt trophies are mounted (#299), as the bestiary asks it: Exile Commons keeps each settlement's ward and
 * installs the live one ({@link ExileServices#installTrophyWards}). Without Commons nothing is mounted anywhere.
 */
public interface TrophyWards {
    TrophyWards NONE = (player, species) -> false;

    /**
     * True when a trophy of {@code species} is mounted within {@link com.cybersicilian.exile.rules.hunt.Ward#REVEAL_RADIUS}
     * blocks of the player: the bestiary then shows that species' weaknesses stage, studied or not.
     */
    boolean revealsNear(ServerPlayer player, ResourceLocation species);
}
