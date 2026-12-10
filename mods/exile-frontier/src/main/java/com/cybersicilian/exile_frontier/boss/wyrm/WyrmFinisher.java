package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Fired, the Crucible Wyrm's finisher (docs/bosses/finishers.md, rung 17; #3104): it coils round the spent player in
 * its kiln-glass beads ({@code coil_seize}, the ring closing at {@link WyrmRig#SEIZE_IMPACT}) and fires the coil white
 * ({@code fire}, at {@link WyrmRig#FIRE_IMPACT}). Death: "was fired by". Its verb frees them: ride it, and break the bead
 * that holds them from its back; breaking any of the three beads behind its head (the coil's grip) lets them go, as
 * does a blow worth the finisher's flinch. Listed in {@code BossFinishers}.
 */
public final class WyrmFinisher {
    private WyrmFinisher() {
    }

    /** The grip ring's radius and how far before the head it stands: where the coil closes. */
    static final double RING = 3.0, RING_FORWARD = 3.5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("crucible_wyrm", BossFinisher.Rung.LATE, RING,
            RING_FORWARD,
            BossFinisher.Grip.at(RING_FORWARD, 0.5),
            // its own clips (crucible_wyrm_moves.finishers), from the breach, the coil seize and the fire
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 14, "finisher_kill", 24, "finisher_break"),
            List.of(WyrmRig.shell(1), WyrmRig.shell(2), WyrmRig.shell(3)),
            (level, at) -> {
                level.sendParticles(WyrmRig.fx(WyrmRig.P_SPARK), at.x, at.y + 1.0, at.z, 40, 0.6, 0.8, 0.6, 0.25);
                level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), at.x, at.y + 1.0, at.z, 20, 0.6, 0.6, 0.6, 0.15);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 3.0F, 0.5F);
                BossImpact.shake(level, at, 16.0, 0.5F, 12);
            });
}
