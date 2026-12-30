package com.cybersicilian.exile_core.body;

import net.minecraft.world.entity.player.Player;

/** An injury model that distinguishes the immediate ache from chronic pain. */
public interface AcuteInjury {
    boolean exile$cool(Player player);
    float exile$visibleHealth(Player player);
}
