package com.cybersicilian.exile_commons.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;

/** Objective sources for service gates; other mods register their own completed objectives. */
public final class ServiceObjectives {
    private static final List<BiPredicate<ServerPlayer, String>> SOURCES = new ArrayList<>();

    private ServiceObjectives() {}

    public static void register(BiPredicate<ServerPlayer, String> source) { SOURCES.add(source); }

    public static boolean done(ServerPlayer player, String objective) {
        return com.cybersicilian.exile_core.progress.Progress.knows(player, objective)
                || SettlementData.get(player.server).hasFlag(objective)
                || SOURCES.stream().anyMatch(source -> source.test(player, objective));
    }
}
