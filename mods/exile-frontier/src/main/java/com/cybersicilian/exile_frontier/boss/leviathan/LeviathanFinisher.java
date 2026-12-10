package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Taken Under, the Sapper Leviathan's finisher (docs/bosses/finishers.md, rung 13; #2999): its three jaws close on the
 * spent player ({@code rear}, then {@code lunge} seizing at {@link #SEIZE}) and it starts to pour back into the floor
 * ({@code dive}, the kill at {@link #KILL}), dragging them down. Death: "was taken under by". Its verb frees them:
 * dragging them down stretches it from the surface to its maw, so its seams are open while it holds
 * ({@code SapperLeviathanEntity.customServerAiStep}); strike any one ({@code SapperLeviathanEntity.hurtPart} calls
 * {@code finisher().free()}). Breaking its teeth lets go too. Its own finisher clips are the model's next pass; it
 * borrows its fight's until then. Listed in {@code BossFinishers}.
 */
public final class LeviathanFinisher {
    private LeviathanFinisher() {
    }

    /** The grip ring's radius and how far before its collar it stands: where the jaws close. */
    static final double RING = 2.5, RING_FORWARD = 4.0;
    static final int SEIZE = 10, KILL = 20;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("sapper_leviathan", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 0.5),
            new BossFinisher.Clips("rear", "lunge", SEIZE, "dive", KILL, "recoil"),
            List.of(LeviathanRig.TEETH),
            (level, at) -> {
                level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.25);
                level.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), at.x, at.y + 0.5, at.z, 30, 1.0, 0.4, 1.0, 0.05);
                LeviathanRig.sound(level, at, LeviathanRig.S_BURROW, 4.0F, 0.6F);
                BossImpact.shake(level, at, 16.0, 0.5F, 12);
            });
}
