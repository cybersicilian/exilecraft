package com.cybersicilian.exile_frontier.reach.client;

import com.cybersicilian.exile_core.music.client.MusicDetune;
import com.cybersicilian.exile_frontier.reach.RiftFindsNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * The music detunes near an open rift (#2379; eldritch-end.md, the broken world): within {@link #RADIUS} blocks of a
 * rift the player has found, the director's track slides flat, down to {@link #DEPTH} at the rift itself. A found rift
 * is any within 24 blocks ({@code reach.RiftFinds}), so this reads the list the star chart's layer holds and needs no
 * packet or block scan of its own.
 */
final class RiftDetune {
    static final double RADIUS = 32;
    /** The pitch at the rift itself (1 is true). */
    static final double DEPTH = 0.94;

    private RiftDetune() {}

    static void install() {
        MusicDetune.source = RiftDetune::pitch;
    }

    static double pitch() {
        var player = Minecraft.getInstance().player;
        if (player == null || player.level().dimension() != Level.OVERWORLD) return 1.0;
        double nearest = Double.MAX_VALUE;
        for (RiftFindsNet.Entry e : RiftMapLayer.held()) {
            nearest = Math.min(nearest, Math.sqrt(e.pos().distToCenterSqr(player.position())));
        }
        if (nearest >= RADIUS) return 1.0;
        return DEPTH + (1.0 - DEPTH) * (nearest / RADIUS);
    }
}
