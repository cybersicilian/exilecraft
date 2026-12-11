package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;

/**
 * Drawn In, the Hollow Star's finisher (docs/bosses/finishers.md, row 20): its Draw pulls a spent player across the
 * field into the awake face, where they are unmade. Death: "was drawn into". Its verb frees them: a star carried home
 * while the draw holds breaks it (slice 2's Homeward Ring calls {@code finisher().free()} on a delivery). Listed in
 * {@code BossFinishers}.
 */
public final class HollowStarFinisher {
    private HollowStarFinisher() {
    }

    /** The grip ring's radius, its distance out from the Star's centre (just off the awake face), and where the held
     * player hangs: against the face, at its middle. */
    static final double RING = 4.0, RING_FORWARD = 16.0, HOLD_FORWARD = 12.6, HOLD_UP = 12.0;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("hollow_star", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(HOLD_FORWARD, HOLD_UP),
            // Its own four beats, from cast_motion and heart_pulse (hollow_star_clips.finishers, #3148): seize 10, pulse 14 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 10, "finisher_kill", 14, "finisher_break"),
            List.of(),
            (level, at) -> {
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOTE), at.x, at.y + 1.0, at.z,
                        60, 0.6, 1.0, 0.6, -0.2);
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), at.x, at.y + 1.0, at.z,
                        12, 0.4, 0.6, 0.4, 0.05);
                BossSound.play(level, at, HollowStarRig.S_DEATH, 3.0F, 1.6F);
                BossImpact.shake(level, at, 16.0, 0.4F, 10);
            });
}
