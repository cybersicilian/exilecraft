package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Stooped On, the Iron Harrier's finisher (docs/bosses/finishers.md, rung 15; #3001): it drops onto the spent player
 * ({@code stoop}), pins them under its talons ({@code rake}, seizing at {@link #SEIZE}) and drives its beak down
 * ({@code downbeat}, the kill at {@link #KILL}). Death: "was stooped on by". Its verb frees them: anyone above its stall
 * line and it cannot help itself, it lets go to climb after them ({@code IronHarrierEntity.startClimb} drops its blows,
 * which frees the hold). It breaks no part to let go: its talons have no stump yet. Its own finisher clips are the
 * model's next pass; it borrows its fight's until then. Listed in {@code BossFinishers}.
 */
public final class HarrierFinisher {
    private HarrierFinisher() {
    }

    /** The grip ring's radius and how far before its hull it stands: under its talons. */
    static final double RING = 2.5, RING_FORWARD = 2.0;
    static final int SEIZE = 8, KILL = 20;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("iron_harrier", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 0.3),
            new BossFinisher.Clips("stoop", "rake", SEIZE, "downbeat", KILL, "stall"),
            List.of(),
            (level, at) -> {
                level.sendParticles(HarrierRig.fx(HarrierRig.P_SPARK), at.x, at.y + 0.5, at.z, 24, 0.5, 0.4, 0.5, 0.25);
                level.sendParticles(HarrierRig.fx(HarrierRig.P_DUST), at.x, at.y + 0.3, at.z, 30, 1.2, 0.3, 1.2, 0.06);
                HarrierRig.sound(level, at, HarrierRig.S_RAKE, 4.0F, 0.7F);
                BossImpact.shake(level, at, 16.0, 0.5F, 12);
            });
}
