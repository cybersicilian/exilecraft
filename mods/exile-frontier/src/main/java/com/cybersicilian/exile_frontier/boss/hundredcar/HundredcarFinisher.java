package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Overrun, the Hundredcar's finisher (docs/bosses/30-hundredcar.md § Finisher, docs/bosses/finishers.md; #3078): the
 * head rears over a spent player with its crown spinning and comes down on them, and the train pours over them into
 * the ground. Death: "was overrun by". Its verb frees them: break any open coupling and the train lurches, the head
 * drops short ({@code HundredcarEntity.events}: a cut drops its blows, which frees the hold). No part of the head lets
 * go, so its grips are empty. Its clips are its own ({@code finisher_mark} to {@code finisher_break}), which
 * {@code BossFinisher} plays without a row in the rig. Listed in {@code BossFinishers}.
 */
public final class HundredcarFinisher {
    private HundredcarFinisher() {
    }

    /** The grip ring's radius and how far before the crown it stands: under the reared head. */
    static final double RING = 2.5, RING_FORWARD = 3.5;
    static final int SEIZE = 8, KILL = 8;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("hundredcar", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 0.2),
            new BossFinisher.Clips("finisher_mark", "finisher_seize", SEIZE, "finisher_kill", KILL, "finisher_break"),
            List.of(),
            (level, at) -> {
                level.sendParticles(HundredcarRig.fx(HundredcarRig.P_SPOIL), at.x, at.y + 0.5, at.z, 40, 1.2, 0.5, 1.2, 0.2);
                level.sendParticles(HundredcarRig.fx(HundredcarRig.P_DUST), at.x, at.y + 0.3, at.z, 30, 1.5, 0.3, 1.5, 0.05);
                HundredcarRig.sound(level, at, HundredcarRig.S_RUMBLE, 5.0F, 0.8F);
                BossImpact.shake(level, at, 20.0, 0.7F, 14);
            });
}
