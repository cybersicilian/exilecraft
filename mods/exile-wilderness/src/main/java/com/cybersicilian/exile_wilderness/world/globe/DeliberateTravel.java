package com.cybersicilian.exile_wilderness.world.globe;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;

/**
 * The globe's own crossings are deliberate: a mod that refuses travel into or out of its dimension unless its own
 * portal sends you (MineTorio cancels every crossing of its biter world but its gate's) lets them through. Only moves
 * made inside {@link #run} are let through, on the server thread; every other cancel stands. Listened to last, with
 * cancelled events, so it sees the guard's verdict ({@code Globes.register}).
 */
public final class DeliberateTravel {
    /** Set while one of the globe's crossings moves an entity. Server thread only. */
    private static boolean crossing;

    private DeliberateTravel() {
    }

    /** Runs a move the globe means, so no dimension guard refuses it. */
    public static void run(Runnable move) {
        boolean was = crossing;
        crossing = true;
        try {
            move.run();
        } finally {
            crossing = was;
        }
    }

    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (crossing && event.isCanceled() && event.getEntity().level() instanceof ServerLevel) {
            event.setCanceled(false);
        }
    }
}
