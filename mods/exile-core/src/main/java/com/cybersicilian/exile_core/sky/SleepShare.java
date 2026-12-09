package com.cybersicilian.exile_core.sky;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Half the players asleep skip the night (Ian, 2026-12-09, in place of Morpheus, which has no 1.21.1 build). Vanilla's
 * {@code playersSleepingPercentage} already counts sleepers and shows "X/Y sleeping"; {@link LocalSky} wakes them at
 * their own morning after that check. A new world starts at {@link #NEW_WORLD}; an existing world keeps its value, and
 * {@code /gamerule playersSleepingPercentage} still changes it.
 */
public final class SleepShare {
    /** Percent of the players in a dimension who must sleep to skip the night (vanilla's default is 100). */
    public static final int NEW_WORLD = 50;

    private SleepShare() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, SleepShare::onNewWorld);
    }

    /** Fired once, when a new world's spawn is first chosen; heard even when a mod cancels it to name the spawn. */
    static void onNewWorld(LevelEvent.CreateSpawnPosition e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        level.getGameRules().getRule(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE).set(NEW_WORLD, level.getServer());
    }
}
