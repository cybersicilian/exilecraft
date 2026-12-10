package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Stopped, the Escapement's finisher (docs/bosses/finishers.md, rung 10; #3103): it locks time on the spent player
 * alone, the right anchor pointed at them ({@code stop}, the clunk at {@link EscapementRig#STOP_IMPACT}), and as the
 * lock lets go its pendulum swings out through the case and through them ({@code swing_through}). Death: "was stopped
 * by". Its verb frees them: walk the stopped moment and strike its escape wheel while the lock holds. Breaking the wheel
 * (or the right forearm that points) lets them go, as does a blow worth the finisher's flinch. Listed in
 * {@code BossFinishers}.
 */
public final class EscapementFinisher {
    private EscapementFinisher() {
    }

    /** The grip ring's radius and how far before it the ring stands: where the right anchor points. */
    static final double RING = 3.0, RING_FORWARD = 4.0;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("escapement", BossFinisher.Rung.LATE, RING,
            RING_FORWARD,
            BossFinisher.Grip.at(RING_FORWARD, 0.0),
            // its own clips (escapement_moves.finishers), from the lock, the stop and the swing through
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 10, "finisher_kill", 12, "finisher_break"),
            List.of(EscapementRig.WHEEL, EscapementRig.RIGHT_FOREARM),
            (level, at) -> {
                level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), at.x, at.y + 1.0, at.z, 30, 0.5, 0.8, 0.5, 0.2);
                level.sendParticles(EscapementRig.fx(EscapementRig.P_RING), at.x, at.y + 1.0, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0F, 0.5F);
                BossImpact.shake(level, at, 16.0, 0.5F, 12);
            });
}
