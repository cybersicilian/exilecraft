package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Fed to the Worm (docs/bosses/25-concord-engine.md § Finisher, docs/bosses/finishers.md; #2074): the crane's hook
 * lifts them off the floor before the collar and lowers them into the worm's jaws. It needs the hook and the jaws in
 * one body ({@code ConcordEngineEntity.canFinish}: the reins and the bedplate both holding). The grip is the reins:
 * spring them (knot two booms) and the hook lets go; the bedplate's bared bolts free them too.
 *
 * <p>The Concord's own model is the coupling hardware, so its beats play the hardware's clips (the reins hauling,
 * a relock's clamp). The hook and the jaws are the engines' own: {@link ConcordEngineEntity#finisherPartners} lends
 * each beat to the crane and the worm, which play their {@code shared_*} clips (crane_foreman_moves.py,
 * sapper_leviathan_moves.py; #3459): the crane slews its hook round over the bow, lifts the player at {@link #SEIZE}
 * ticks and pays them down into the jaws at {@link #KILL}, as the worm rears, gapes and snaps.
 */
public final class ConcordFinisher {
    private ConcordFinisher() {
    }

    /** The grip ring's radius and how far before the collar the hook comes down. */
    static final double RING = 2.5, RING_FORWARD = 7.0;
    static final int SEIZE = 12, KILL = 30;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("concord_engine", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 4.0),
            new BossFinisher.Clips("stagger", "relock_reins", SEIZE, "reins_spring", KILL, "stagger"),
            List.of(ConcordRig.REINS, ConcordRig.BEDPLATE),
            (level, at) -> {
                level.sendParticles(ConcordRig.fx(ConcordRig.P_STEAM), at.x, at.y + 1.0, at.z, 40, 1.0, 0.8, 1.0, 0.1);
                ConcordRig.sound(level, at, ConcordRig.S_SPRING, 5.0F, 0.6F);
                BossImpact.shake(level, at, 18.0, 0.6F, 12);
            });
}
