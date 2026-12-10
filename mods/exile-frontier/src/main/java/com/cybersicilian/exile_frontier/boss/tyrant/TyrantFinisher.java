package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Earthed, the Arc Tyrant's finisher (docs/bosses/finishers.md, rung 18; #3105): it lifts the spent player overhead in
 * both claws as its lightning rod ({@code lift}, the claws closing at {@link TyrantRig#LIFT_IMPACT}), and the stroke
 * comes down through them to earth ({@code rod_stroke}, at {@link TyrantRig#STROKE_IMPACT}). Death: "was earthed by".
 * Its verb frees them: throw the breaker and the stroke takes the spire instead; until the breaker stands are blocks
 * (slice 2), breaking either claw's forearm lets them go, as does a blow worth the finisher's flinch. Listed in
 * {@code BossFinishers}.
 */
public final class TyrantFinisher {
    private TyrantFinisher() {
    }

    /** The grip ring's radius and how far before it the ring stands: where its claws reach down. */
    static final double RING = 2.5, RING_FORWARD = 2.5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("arc_tyrant", BossFinisher.Rung.LATE, RING,
            RING_FORWARD,
            BossFinisher.Grip.at(RING_FORWARD, 3.0),
            // its own clips (arc_tyrant_moves.finishers), from the charged air, the lift and the rod stroke
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 12, "finisher_kill", 20, "finisher_break"),
            List.of(TyrantRig.LEFT_FOREARM, TyrantRig.RIGHT_FOREARM),
            (level, at) -> {
                level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), at.x, at.y + 1.0, at.z, 60, 0.4, 2.0, 0.4, 0.3);
                level.sendParticles(TyrantRig.fx(TyrantRig.P_FLARE), at.x, at.y + 2.0, at.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3.0F, 1.2F);
                BossImpact.shake(level, at, 20.0, 0.6F, 12);
            });
}
