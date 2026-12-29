package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Work done by a player or witnessed at a shared machine. No owner, town or party required. */
public final class WorkEvidence {
    private WorkEvidence() {}

    public static void credit(ServerPlayer player, String action) {
        if (player.isAlive() && !player.isSpectator() && !(player instanceof FakePlayer))
            ExileHints.fire(player, "exile_core:work", action);
    }

    public static void nearby(Level level, BlockPos pos, String action) {
        if (level instanceof ServerLevel server) {
            for (ServerPlayer player : server.players())
                if (pos.closerToCenterThan(player.position(), 12)) credit(player, action);
        }
    }

    /** Include every branch on the sampled tick so the first sink cannot hide later ones. */
    public static boolean sample(long now, long last) {
        return now == last || now - last >= 40;
    }

    public static void span(Level level, BlockPos a, BlockPos b) {
        if (a.distSqr(b) < 64 || !(level instanceof ServerLevel server)) return;
        for (ServerPlayer player : server.players()) {
            if (a.closerToCenterThan(player.position(), 12) || b.closerToCenterThan(player.position(), 12))
                credit(player, "transmit");
        }
    }
}
