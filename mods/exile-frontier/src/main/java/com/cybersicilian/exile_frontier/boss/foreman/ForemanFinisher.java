package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import java.util.List;

/**
 * Clamshelled, the Crane Foreman's finisher (docs/bosses/finishers.md, rung 14; #3000): the bucket's jaws close on the
 * spent player and lift them ({@code bucket_scoop}, seizing at {@link #SEIZE}), and the wrecking ball draws back to
 * swing into the bucket ({@code ball_swing}, the kill at {@link #KILL}). Death: "was clamshelled by". Its verb frees
 * them: make another head's strike cross the bucket's boom, and the knot springs the jaws open
 * ({@code CraneForemanEntity.knot} calls {@code finisher().free()} when the bucket is in it). Cutting the bucket's hoses
 * or breaking the bucket frees too. Its own finisher clips are the model's next pass; it borrows its fight's until then.
 * Listed in {@code BossFinishers}.
 */
public final class ForemanFinisher {
    private ForemanFinisher() {
    }

    /** The grip ring's radius and how far before its chassis the bucket closes. */
    static final double RING = 2.5, RING_FORWARD = 6.0;
    static final int SEIZE = 14, KILL = 30;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("crane_foreman", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 3.0),
            new BossFinisher.Clips("two_hand", "bucket_scoop", SEIZE, "ball_swing", KILL, "wrench"),
            List.of(Head.BUCKET.hose(), Head.BUCKET.bone()),
            (level, at) -> {
                level.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), at.x, at.y + 1.0, at.z, 40, 0.8, 0.8, 0.8, 0.3);
                level.sendParticles(ForemanRig.fx(ForemanRig.P_SAND), at.x, at.y + 0.5, at.z, 30, 1.0, 0.4, 1.0, 0.1);
                ForemanRig.sound(level, at, ForemanRig.sound(Head.BALL), 5.0F, 0.6F);
                BossImpact.shake(level, at, 18.0, 0.6F, 12);
            });
}
