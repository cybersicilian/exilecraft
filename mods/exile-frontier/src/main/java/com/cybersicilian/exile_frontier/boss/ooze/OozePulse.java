package com.cybersicilian.exile_frontier.boss.ooze;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Dissonant phase three's Pulse (docs/bosses/02-ooze-regent.md § Dissonant phase three, #2650): the woken nucleus
 * rings through every scrap of its gel on the floor. Tell: every puddle brightens blue-white and a hum rises for
 * {@link #TELL} ticks. Then everyone standing on gel film (the puddles, and the drained pit's floor) takes
 * {@link #PULSE} of the Settle's blow; anyone inside the Regent takes none. The first Pulse of a cycle comes while its
 * faces are open (be inside, or on clear floor), the second while it is closed (clear floor).
 */
final class OozePulse {
    static final int TELL = 30;
    /** 12% of an on-band player: about half the Settle's 25%. */
    static final float PULSE = 0.48F;

    private final OozeRegentEntity regent;
    private int left = -1;

    OozePulse(OozeRegentEntity regent) {
        this.regent = regent;
    }

    /** The hum starts; it lands {@link #TELL} ticks on. */
    void cue(ServerLevel level) {
        left = TELL;
        OozeRig.sound(level, regent.position(), "pulse_hum", 2.5F, 0.5F);
    }

    void tick(ServerLevel level) {
        if (left < 0) return;
        if (left == 0) {
            left = -1;
            land(level);
            return;
        }
        int into = TELL - left--;
        if (into % 5 == 0) {
            int motes = 1 + into / 10; // brighter as it rises
            film(level, p -> level.sendParticles(OozeRig.fx(OozeRig.P_MOTE), p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5,
                    motes, 0.35, 0.02, 0.35, 0.0));
            if (into % 10 == 0) OozeRig.sound(level, regent.position(), "pulse_hum", 1.5F, 0.5F + into / 40.0F);
        }
    }

    private void land(ServerLevel level) {
        if (!regent.isAlive() || regent.beneath()) return;
        for (Player p : regent.players(OozeRegentEntity.PRESENT)) {
            if (regent.inside().holds(p) || !onFilm(level, p)) continue;
            regent.strike(p, PULSE, Vec3.ZERO, 0.0);
        }
        film(level, p -> level.sendParticles(OozeRig.fx(OozeRig.P_SPARK), p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5,
                2, 0.3, 0.1, 0.3, 0.05));
        OozeRig.sound(level, regent.position(), "pulse", 2.5F, 0.6F);
    }

    /** Whether {@code p} stands in a film block (the film is a pixel deep, so its feet share the block). */
    static boolean onFilm(ServerLevel level, Player p) {
        return level.getBlockState(p.blockPosition()).is(OozeRegistry.GEL_FILM.get());
    }

    private void film(ServerLevel level, Consumer<BlockPos> each) {
        regent.film().positions().forEach(each);
        regent.terrain().pitFilm(level, each);
    }
}
